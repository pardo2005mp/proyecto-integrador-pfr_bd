import analisis.AnalisisDescriptivo
import controllers.LimpiezaController
import java.io.File
import lectura.LectorCsv
import views.ConsolaView

// PFR-04: análisis descriptivo del dataset, antes (crudo) y después (depurado) de la limpieza
//   sbt "runMain AnalizarDatos"
object AnalizarDatos:

  private val rutaPorDefecto = "data/pi_movies_complete.csv"

  def main(args: Array[String]): Unit =
    ejecutar(args.headOption.getOrElse(rutaPorDefecto))

  def ejecutar(ruta: String = rutaPorDefecto): Boolean =
    val analisis = LectorCsv.leerArchivo(ruta).map { lectura =>
      val limpieza = LimpiezaController.limpiar(File(ruta).getName, lectura)
      AnalisisDescriptivo.analizar(lectura, limpieza.peliculas.map(_.pelicula))
    }
    ConsolaView.mostrarResultado(analisis)(ConsolaView.mostrarAnalisis)
