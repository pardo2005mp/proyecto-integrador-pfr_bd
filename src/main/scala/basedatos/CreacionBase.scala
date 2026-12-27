package basedatos

import basedatos.Conexion.DatosConexion
import cats.effect.IO
import cats.syntax.all.*
import doobie.*
import doobie.implicits.*
import scala.io.{Codec, Source}
import scala.util.Using

// Crea la base peliculas_db ejecutando sql/01_crear_base.sql desde Scala, así no hace falta abrir Workbench.
// El script borra la base si ya existe, por eso se conecta al servidor sin elegir ninguna base.
object CreacionBase:

  // jdbc:mysql://localhost:3306/peliculas_db?... -> jdbc:mysql://localhost:3306/?...
  def urlServidor(url: String): String =
    url.replaceFirst("^(jdbc:mysql://[^/?]+)/[^?]*", "$1/")

  // Sentencias del script: se quitan los comentarios (--) y se separa por punto y coma
  def sentencias(script: String): List[String] =
    script.linesIterator
      .map { linea =>
        linea.indexOf("--") match
          case -1     => linea
          case inicio => linea.take(inicio)
      }
      .mkString("\n")
      .split(";")
      .map(_.trim)
      .filter(_.nonEmpty)
      .toList

  // El SHOW TABLES del final del script devuelve filas y no se puede ejecutar como update: se salta
  private def devuelveFilas(sentencia: String): Boolean =
    val inicio = sentencia.toUpperCase
    inicio.startsWith("SHOW") || inicio.startsWith("SELECT")

  // Ejecuta las sentencias una tras otra con el mismo pool de Conexion. Devuelve cuántas fueron
  // y las tablas que quedaron en la base (SHOW TABLES en la misma conexión, después del USE)
  def crear(datos: DatosConexion, rutaScript: String): IO[(Int, List[String])] =
    IO.blocking(Using(Source.fromFile(rutaScript)(using Codec.UTF8))(_.mkString)).flatMap(IO.fromTry).flatMap { script =>
      val ddl = sentencias(script).filterNot(devuelveFilas)
      Conexion.pool(datos.copy(url = urlServidor(datos.url))).use { xa =>
        val programa = ddl.traverse_(sentencia => Fragment.const(sentencia).update.run) *> sql"SHOW TABLES".query[String].to[List]
        programa.transact(xa).map(tablas => (ddl.size, tablas))
      }
    }
