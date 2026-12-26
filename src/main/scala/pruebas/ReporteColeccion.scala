package pruebas

import controllers.PeliculaController
import views.ConsolaView

// Reporte del avance 1: las 13 reglas sobre la colección de prueba de 19 películas.
// Antes estaba en Main; desde el avance 2 Main limpia el dataset completo.
// Se corre con: sbt "runMain pruebas.ReporteColeccion"
object ReporteColeccion:

  def main(args: Array[String]): Unit =
    ConsolaView.mostrarResumen(PeliculaController.validarColeccion(DatosPrueba.coleccion))
