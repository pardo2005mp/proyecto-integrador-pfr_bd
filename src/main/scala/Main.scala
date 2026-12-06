import controllers.PeliculaController
import pruebas.DatosPrueba
import views.ConsolaView


object Main:
  def main(args: Array[String]): Unit =
    val resumen = PeliculaController.validarColeccion(DatosPrueba.coleccion)
    ConsolaView.mostrarResumen(resumen)
