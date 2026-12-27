import controllers.ExportacionController
import views.ConsolaView

// Proyecto completo: limpia el dataset y escribe un CSV por tabla del modelo lógico en data/salida/
//   sbt "runMain ExportarCsv"                                 (data/pi_movies_complete.csv)
//   sbt "runMain ExportarCsv data/muestra.csv data/prueba"   (otro archivo y otra carpeta)
object ExportarCsv:

  private val rutaPorDefecto = "data/pi_movies_complete.csv"
  private val carpetaPorDefecto = "data/salida"

  def main(args: Array[String]): Unit =
    val ruta = args.lift(0).getOrElse(rutaPorDefecto)
    val carpeta = args.lift(1).getOrElse(carpetaPorDefecto)
    ExportacionController.exportar(ruta, carpeta) match
      case Right((limpieza, exportacion)) => ConsolaView.mostrarExportacion(limpieza, exportacion)
      case Left(error)                    => ConsolaView.mostrarError(error)
