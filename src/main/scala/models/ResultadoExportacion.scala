package models

// Proyecto completo: lo que queda al exportar los datos limpios a CSV y al cargarlos en MySQL

// Un CSV escrito en data/salida/: tabla del modelo lógico y filas que tiene (sin contar el encabezado)
final case class TablaExportada(tabla: String, archivo: String, filas: Int)

// Resumen de la exportación: las tablas en el orden de carga y las decisiones que conviene saber
final case class ResumenExportacion(carpeta: String, tablas: List[TablaExportada], notas: List[String])

// Una tabla cargada en MySQL: filas del CSV, filas que se insertaron y filas que hay en la base al final
final case class TablaCargada(tabla: String, filasCsv: Int, insertadas: Int, enBase: Long, segundos: Double):
  def cuadra: Boolean = filasCsv == insertadas && insertadas.toLong == enBase

// PFR-05: una tabla dentro del script SQL generado (sentencias INSERT y filas)
final case class TablaScript(tabla: String, inserts: Int, filas: Int)
