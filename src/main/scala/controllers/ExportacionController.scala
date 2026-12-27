package controllers

import exportacion.ExportadorCsv
import models.{ResultadoLimpieza, ResumenExportacion}

// Proyecto completo: limpia el dataset (igual que en el avance 2) y deja un CSV por tabla del modelo lógico
object ExportacionController:

  def exportar(rutaDataset: String, carpeta: String): Either[String, (ResultadoLimpieza, ResumenExportacion)] =
    LimpiezaController.procesarArchivo(rutaDataset).flatMap { limpieza =>
      ExportadorCsv
        .exportar(rutaDataset, limpieza.peliculas.map(_.pelicula), carpeta)
        .map(resumen => (limpieza, resumen))
    }
