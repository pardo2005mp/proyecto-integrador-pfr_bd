package models

// Cuántos registros pasan y cuántos no en una regla
final case class ResultadoRegla(
    nombre: String,
    columna: String,
    tipo: String,
    validos: Int,
    invalidos: Int
):
  def total: Int = validos + invalidos

// Reglas que falla una película, con su motivo
final case class DetalleRegistro(id: String, titulo: String, fallos: List[String])

// Lo que el controlador le pasa a la vista
final case class ResumenValidacion(
    totalRegistros: Int,
    resultadosPorRegla: List[ResultadoRegla],
    detalles: List[DetalleRegistro]
):
  def registrosSinFallos: Int = detalles.count(_.fallos.isEmpty)
