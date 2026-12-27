import basedatos.{Conexion, CreacionBase}
import cats.effect.unsafe.implicits.global
import exportacion.ExportadorCsv
import views.ConsolaView

// BD-09: crea la base peliculas_db vacía con sql/01_crear_base.sql (si ya existe, la borra).
// Usa el usuario y la clave de src/main/resources/credenciales.conf.
//   sbt "runMain CrearBaseDatos"
object CrearBaseDatos:

  private val scriptPorDefecto = "sql/01_crear_base.sql"

  def main(args: Array[String]): Unit =
    ejecutar(args.headOption.getOrElse(scriptPorDefecto))

  // Devuelve true si quedaron creadas todas las tablas que necesita la carga (Main lo usa para seguir)
  def ejecutar(script: String = scriptPorDefecto): Boolean =
    val creacion = Conexion.leerDatos().flatMap { datos =>
      CreacionBase.crear(datos, script).attempt.unsafeRunSync().left.map(error => s"No se pudo crear la base: ${error.getMessage}")
    }
    val faltan = creacion.map((_, tablas) => ExportadorCsv.ordenDeCarga.filterNot(tablas.contains)).getOrElse(Nil)
    ConsolaView.mostrarResultado(creacion)((sentencias, tablas) => ConsolaView.mostrarBaseCreada(script, sentencias, tablas, faltan)) &&
      faltan.isEmpty
