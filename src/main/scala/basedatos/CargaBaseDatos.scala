package basedatos

import basedatos.Conexion.DatosConexion
import cats.effect.{IO, Resource}
import cats.syntax.all.*
import doobie.*
import doobie.implicits.*
import exportacion.ExportadorCsv
import java.io.File
import kantan.csv.*
import kantan.csv.ops.*
import models.TablaCargada
import scala.io.Codec

// Proyecto completo: carga en MySQL los CSV que deja ExportarCsv (data/salida/) usando el pool de Conexion.
// Va una tabla después de otra, en el orden de las claves foráneas, y cada tabla por lotes:
// un lote es un INSERT con varias filas y su propia transacción. Sin hilos: cada lote espera al anterior.
object CargaBaseDatos:

  private given Codec = Codec.UTF8

  // MySQL acepta hasta 65 535 valores (?) en una sentencia: se deja margen
  private val maximoValoresPorSentencia = 60000

  // Los nombres de tabla y columna se pegan en el INSERT: solo se aceptan letras, números y _
  private val patronNombre = "[a-z][a-z0-9_]*".r

  private type Lector = CsvReader[ReadResult[List[String]]]

  // Filas leídas del CSV e insertadas hasta el momento
  private final case class Progreso(leidas: Int, insertadas: Int)

  def cargar(carpeta: String, datos: DatosConexion, avisar: TablaCargada => IO[Unit]): IO[List[TablaCargada]] =
    Conexion.pool(datos).use { xa =>
      // traverse con IO va en orden: una tabla no empieza hasta que termina la anterior
      comprobarVacias(xa) *>
        ExportadorCsv.ordenDeCarga.traverse { tabla =>
          cargarTabla(File(carpeta, s"$tabla.csv"), tabla, datos.filasPorLote, xa).flatTap(avisar)
        }
    }

  // Para no duplicar datos: solo se carga si las 17 tablas existen y están vacías
  private def comprobarVacias(xa: Transactor[IO]): IO[Unit] =
    ExportadorCsv.ordenDeCarga.traverse(tabla => contar(tabla).map(filas => (tabla, filas))).transact(xa).flatMap { conteos =>
      conteos.filter((_, filas) => filas > 0) match
        case Nil => IO.unit
        case conDatos =>
          val detalle = conDatos.map((tabla, filas) => s"$tabla: $filas filas").mkString(", ")
          IO.raiseError(IllegalStateException(s"la base ya tiene datos ($detalle). Ejecute de nuevo sql/01_crear_base.sql"))
    }

  private def contar(tabla: String): ConnectionIO[Long] =
    (fr"SELECT COUNT(*) FROM" ++ Fragment.const(tabla)).query[Long].unique

  private def cargarTabla(archivo: File, tabla: String, filasPorLote: Int, xa: Transactor[IO]): IO[TablaCargada] =
    val carga = abrir(archivo).use { lector =>
      leerEncabezado(lector, archivo).flatMap { columnas =>
        val porLote = (maximoValoresPorSentencia / columnas.size).min(filasPorLote).max(1)
        insertarLotes(lector.iterator.grouped(porLote), tabla, columnas, xa, Progreso(0, 0))
      }
    }
    carga.timed.flatMap { (tiempo, progreso) =>
      contar(tabla).transact(xa).map { enBase =>
        TablaCargada(tabla, progreso.leidas, progreso.insertadas, enBase, tiempo.toMillis / 1000.0)
      }
    }

  // Resource: el archivo se cierra solo al terminar la tabla, aunque falle un INSERT
  private def abrir(archivo: File): Resource[IO, Lector] =
    Resource.eval(
      IO.raiseUnless(archivo.isFile)(
        IllegalStateException(s"no existe ${archivo.getPath}. Primero hay que exportar los CSV (opción 4 del menú)")
      )
    ) *> Resource.fromAutoCloseable(IO.blocking(archivo.asCsvReader[List[String]](rfc)))

  // La primera fila del CSV trae los nombres de las columnas (los mismos de la tabla)
  private def leerEncabezado(lector: Lector, archivo: File): IO[List[String]] =
    IO.blocking(Option.when(lector.hasNext)(lector.next())).flatMap {
      case Some(Right(columnas)) if columnas.nonEmpty && columnas.forall(patronNombre.matches) => IO.pure(columnas)
      case _ => IO.raiseError(IllegalStateException(s"${archivo.getName} no tiene un encabezado válido"))
    }

  // Toma el siguiente lote, lo inserta y sigue con el resto (recursión: no hay while ni var)
  private def insertarLotes(
      lotes: Iterator[Seq[ReadResult[List[String]]]],
      tabla: String,
      columnas: List[String],
      xa: Transactor[IO],
      progreso: Progreso
  ): IO[Progreso] =
    IO.blocking(lotes.nextOption()).flatMap {
      case None => IO.pure(progreso)
      case Some(lote) =>
        lote.toList.partitionMap(identity) match
          case (error :: _, _) =>
            IO.raiseError(IllegalStateException(s"$tabla.csv tiene una fila mal formada después de la fila ${progreso.leidas}: ${error.getMessage}"))
          case (Nil, filas) =>
            insertar(tabla, columnas, filas).transact(xa).flatMap { insertadas =>
              insertarLotes(lotes, tabla, columnas, xa, Progreso(progreso.leidas + filas.size, progreso.insertadas + insertadas))
            }
    }

  // INSERT INTO tabla (col1, col2) VALUES (?, ?), (?, ?), ...   Una celda vacía va como NULL
  private def insertar(tabla: String, columnas: List[String], filas: List[List[String]]): ConnectionIO[Int] =
    val inicio = Fragment.const0(s"INSERT INTO $tabla (${columnas.mkString(", ")}) VALUES ")
    val valores = filas.map { fila =>
      fr0"(" ++ fila.map(celda => fr0"${Option(celda).filter(_.nonEmpty)}").intercalate(fr0", ") ++ fr0")"
    }
    (inicio ++ valores.intercalate(fr0", ")).update.run
