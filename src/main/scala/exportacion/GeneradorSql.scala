package exportacion

import java.io.{File, PrintWriter}
import java.nio.charset.StandardCharsets
import kantan.csv.*
import kantan.csv.ops.*
import models.TablaScript
import scala.io.Codec
import scala.util.{Try, Using}

// PFR-05: genera el script SQL que carga los datos depurados (data/salida/carga_peliculas.sql).
// Lee los 17 CSV limpios en el orden de las claves foráneas y escribe un INSERT por cada lote de filas.
// Se ejecuta en MySQL con: mysql -u root -p < data/salida/carga_peliculas.sql
object GeneradorSql:

  private given Codec = Codec.UTF8

  val filasPorInsert = 1000

  // Columnas numéricas: van sin comillas. Las demás son texto o fecha y van entre comillas.
  private val numericas: Map[String, Set[String]] = Map(
    "genero" -> Set("id"),
    "compania" -> Set("id"),
    "palabra_clave" -> Set("id"),
    "coleccion" -> Set("id"),
    "persona" -> Set("id", "gender"),
    "usuario" -> Set("user_id"),
    "pelicula" -> Set("id", "runtime", "budget", "revenue", "popularity", "vote_average", "vote_count", "adult", "video",
      "coleccion_id"),
    "pelicula_genero" -> Set("pelicula_id", "genero_id"),
    "pelicula_compania" -> Set("pelicula_id", "compania_id"),
    "pelicula_pais" -> Set("pelicula_id"),
    "pelicula_idioma" -> Set("pelicula_id"),
    "pelicula_palabra_clave" -> Set("pelicula_id", "palabra_clave_id"),
    "actuacion" -> Set("pelicula_id", "persona_id", "cast_id", "cast_order"),
    "trabajo" -> Set("pelicula_id", "persona_id"),
    "calificacion" -> Set("pelicula_id", "user_id", "rating", "timestamp")
  )

  private val patronNumero = "-?[0-9]+(\\.[0-9]+)?".r

  // ---------- Parte pura: de una celda del CSV a un valor de SQL ----------

  // Celda vacía -> NULL. Número -> tal cual. Texto -> entre comillas simples, con \ y ' escapados
  // (en MySQL la barra invertida es carácter de escape, así que se duplica)
  def literal(valor: String, esNumero: Boolean): Either[String, String] =
    if valor.isEmpty then Right("NULL")
    else if esNumero then
      Either.cond(patronNumero.matches(valor), valor, s"'$valor' no es un número")
    else Right("'" + valor.replace("\\", "\\\\").replace("'", "''") + "'")

  // INSERT INTO tabla (col1, col2) VALUES (...), (...);
  def insert(tabla: String, columnas: List[String], filas: List[List[String]]): Either[String, String] =
    val tipos = columnas.map(columna => numericas.getOrElse(tabla, Set.empty).contains(columna))
    val valores = filas.map { fila =>
      if fila.size != columnas.size then Left(s"$tabla: una fila tiene ${fila.size} valores y la tabla ${columnas.size} columnas")
      else
        fila.zip(tipos).foldLeft(Right(Nil): Either[String, List[String]]) { case (acumulado, (valor, esNumero)) =>
          acumulado.flatMap(lista => literal(valor, esNumero).map(_ :: lista))
        }.map(lista => lista.reverse.mkString("(", ", ", ")"))
    }
    valores
      .foldLeft(Right(Nil): Either[String, List[String]]) { (acumulado, fila) =>
        acumulado.flatMap(lista => fila.map(_ :: lista))
      }
      .map(lista => s"INSERT INTO $tabla (${columnas.mkString(", ")}) VALUES\n" + lista.reverse.mkString(",\n") + ";\n")

  // ---------- Escribir el archivo ----------

  def generar(carpetaCsv: String, archivoSql: String): Either[String, List[TablaScript]] =
    val faltan = ExportadorCsv.ordenDeCarga.filterNot(tabla => File(carpetaCsv, s"$tabla.csv").isFile)
    if faltan.nonEmpty then Left(s"Faltan CSV en $carpetaCsv: ${faltan.mkString(", ")}. Primero hay que exportar los CSV (opción 4 del menú)")
    else
      Try(Using.resource(PrintWriter(File(archivoSql), StandardCharsets.UTF_8)) { salida =>
        salida.print(encabezado)
        val resultado = ExportadorCsv.ordenDeCarga.foldLeft(Right(Nil): Either[String, List[TablaScript]]) { (acumulado, tabla) =>
          acumulado.flatMap(lista => escribirTabla(File(carpetaCsv, s"$tabla.csv"), tabla, salida).map(_ :: lista))
        }
        salida.print("\nCOMMIT;\n")
        resultado.map(_.reverse)
      }).toEither.left.map(error => s"No se pudo escribir '$archivoSql': ${error.getMessage}").flatten

  // utf8mb4 para los textos en otros alfabetos. Todo va en una sola transacción y las claves foráneas
  // se comprueban fila por fila (no se desactivan). Ejecutado con "<", mysql se detiene en el primer error
  // y la transacción se deshace al cerrar la conexión: la base no queda a medias.
  private val encabezado: String =
    """-- Script de carga de peliculas_db generado por GenerarScriptSql (proyecto integrador PFR + FBD).
      |-- Antes: sql/01_crear_base.sql (base vacía). Ejecutar desde la carpeta del proyecto con:
      |--   mysql -u root -p < data/salida/carga_peliculas.sql
      |--   (en PowerShell: cmd /c "mysql -u root -p < data\salida\carga_peliculas.sql")
      |SET NAMES utf8mb4;
      |USE peliculas_db;
      |START TRANSACTION;
      |""".stripMargin

  private def escribirTabla(archivo: File, tabla: String, salida: PrintWriter): Either[String, TablaScript] =
    Using.resource(archivo.asCsvReader[List[String]](rfc)) { lector =>
      val filas = lector.iterator
      filas.nextOption() match
        case Some(Right(columnas)) =>
          salida.print(s"\n-- $tabla\n")
          filas.grouped(filasPorInsert).foldLeft(Right(TablaScript(tabla, 0, 0)): Either[String, TablaScript]) { (acumulado, lote) =>
            acumulado.flatMap { cuenta =>
              val (errores, buenas) = lote.toList.partitionMap(identity)
              errores.headOption match
                case Some(error) => Left(s"$tabla.csv: fila mal formada (${error.getMessage})")
                case None =>
                  insert(tabla, columnas, buenas).map { sentencia =>
                    salida.print(sentencia)
                    TablaScript(tabla, cuenta.inserts + 1, cuenta.filas + buenas.size)
                  }
            }
          }
        case _ => Left(s"${archivo.getName} no tiene encabezado")
    }
