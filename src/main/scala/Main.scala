import controllers.LimpiezaController
import views.ConsolaView

// Avance 2: lee el dataset completo, lo limpia y muestra el resumen de ejecución.
// Por defecto usa data/pi_movies_complete.csv; se puede pasar otra ruta:
//   sbt "run data/pi_movies_small.csv"
object Main:

  private val rutaPorDefecto = "data/pi_movies_complete.csv"

  def main(args: Array[String]): Unit =
    val ruta = args.headOption.getOrElse(rutaPorDefecto)
    LimpiezaController.procesarArchivo(ruta) match
      case Right(resultado) => ConsolaView.mostrarLimpieza(resultado)
      case Left(error)      => ConsolaView.mostrarError(error)
