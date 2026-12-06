package views

import models.{DetalleRegistro, ResultadoRegla, ResumenValidacion}

// Única parte del programa que imprime en consola
object ConsolaView:

  private val separador = "-" * 86

  def mostrarResumen(resumen: ResumenValidacion): Unit =
    formatearResumen(resumen).foreach(println)

  // Arma las líneas del reporte (no imprime)
  def formatearResumen(resumen: ResumenValidacion): List[String] =
    val encabezado = List(
      "RESULTADOS POR REGLA - colección de prueba",
      s"Registros evaluados: ${resumen.totalRegistros}",
      separador,
      f"${"Regla"}%-20s | ${"Columna"}%-21s | ${"Tipo"}%-6s | ${"Válidos"}%7s | ${"Inválidos"}%9s | ${"Total"}%5s",
      separador
    )
    val filasReglas = resumen.resultadosPorRegla.map(formatearRegla)
    val registrosConFallos = resumen.detalles.filter(_.fallos.nonEmpty)
    val pie = List(
      separador,
      s"Registros que cumplen todas las reglas: ${resumen.registrosSinFallos} de ${resumen.totalRegistros}",
      "",
      s"DETALLE DE REGISTROS CON PROBLEMAS (${registrosConFallos.size})"
    )
    encabezado ++ filasReglas ++ pie ++ registrosConFallos.flatMap(formatearDetalle)

  private def formatearRegla(resultado: ResultadoRegla): String =
    f"${resultado.nombre}%-20s | ${resultado.columna}%-21s | ${resultado.tipo}%-6s | " +
      f"${resultado.validos}%7d | ${resultado.invalidos}%9d | ${resultado.total}%5d"

  private def formatearDetalle(detalle: DetalleRegistro): List[String] =
    s"  id ${detalle.id} - ${detalle.titulo}" :: detalle.fallos.map(fallo => s"      * $fallo")
