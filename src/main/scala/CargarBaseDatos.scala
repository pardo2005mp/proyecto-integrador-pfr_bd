import basedatos.{CargaBaseDatos, Conexion}
import cats.effect.IO
import cats.effect.unsafe.implicits.global
import views.ConsolaView

// Proyecto completo: carga en MySQL los CSV de data/salida/ con el pool de conexiones (doobie + HikariCP).
// Opción 7 del menú de Main. Antes hay que exportar los CSV (opción 4) y crear la base (opción 6)
object CargarBaseDatos:

  private val carpetaPorDefecto = "data/salida"

  def main(args: Array[String]): Unit =
    ejecutar(args.headOption.getOrElse(carpetaPorDefecto))

  // true solo si la carga terminó y todas las tablas cuadran con sus CSV
  def ejecutar(carpeta: String = carpetaPorDefecto): Boolean =
    val carga = Conexion.leerDatos().flatMap { datos =>
      ConsolaView.mostrarInicioCarga(carpeta)
      CargaBaseDatos.cargar(carpeta, datos, tabla => IO(ConsolaView.mostrarTablaCargada(tabla)))
        .attempt
        .unsafeRunSync()
        .left.map(error => s"No se pudo cargar la base: ${error.getMessage}")
    }
    ConsolaView.mostrarResultado(carga)(ConsolaView.mostrarFinCarga) && carga.exists(_.forall(_.cuadra))
