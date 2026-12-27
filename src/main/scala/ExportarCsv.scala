import controllers.ExportacionController
import views.ConsolaView

// Proyecto completo: limpia el dataset y escribe un CSV por tabla del modelo lógico en data/salida/
//   sbt "runMain ExportarCsv"                                 (data/pi_movies_complete.csv)
//   sbt "runMain ExportarCsv data/muestra.csv data/prueba"   (otro archivo y otra carpeta)
object ExportarCsv:

  private val rutaPorDefecto = "data/pi_movies_complete.csv"
  private val carpetaPorDefecto = "data/salida"

  def main(args: Array[String]): Unit =
    ejecutar(args.lift(0).getOrElse(rutaPorDefecto), args.lift(1).getOrElse(carpetaPorDefecto))

  // Devuelve true si terminó bien (Main lo usa para seguir con el siguiente paso)
  def ejecutar(ruta: String = rutaPorDefecto, carpeta: String = carpetaPorDefecto): Boolean =
    ConsolaView.mostrarResultado(ExportacionController.exportar(ruta, carpeta)) { (limpieza, exportacion) =>
      ConsolaView.mostrarExportacion(limpieza, exportacion)
    }
