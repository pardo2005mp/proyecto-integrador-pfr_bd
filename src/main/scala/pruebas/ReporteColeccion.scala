package pruebas

import controllers.PeliculaController
import views.ConsolaView

// Reporte del avance 1: las 13 reglas sobre la colección de prueba de 19 películas.
// No está en el menú de Main: se ejecuta con Run sobre este objeto en IntelliJ
object ReporteColeccion:

  def main(args: Array[String]): Unit =
    ConsolaView.mostrarResumen(PeliculaController.validarColeccion(DatosPrueba.coleccion))
