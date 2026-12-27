import basedatos.{CargaBaseDatos, Conexion}
import cats.effect.IO
import cats.effect.unsafe.implicits.global
import views.ConsolaView

// Proyecto completo: carga en MySQL los CSV de data/salida/ con el pool de conexiones (doobie + HikariCP).
// Antes: 1) crear la base con sql/01_crear_base.sql, 2) generar los CSV con sbt "runMain ExportarCsv"
// y 3) poner el usuario y la clave de MySQL en src/main/resources/credenciales.conf.
//   sbt "runMain CargarBaseDatos"
object CargarBaseDatos:

  private val carpetaPorDefecto = "data/salida"

  def main(args: Array[String]): Unit =
    val carpeta = args.headOption.getOrElse(carpetaPorDefecto)
    Conexion.leerDatos() match
      case Left(error) => ConsolaView.mostrarError(error)
      case Right(datos) =>
        ConsolaView.mostrarInicioCarga(carpeta)
        CargaBaseDatos.cargar(carpeta, datos, tabla => IO(ConsolaView.mostrarTablaCargada(tabla))).attempt.unsafeRunSync() match
          case Right(tablas) => ConsolaView.mostrarFinCarga(tablas)
          case Left(error)   => ConsolaView.mostrarError(s"No se pudo cargar la base: ${error.getMessage}")
