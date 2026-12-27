package models

// PFR-04: resultados del análisis descriptivo

// Resumen de una columna numérica (la desviación es la muestral, con n - 1)
final case class ResumenNumerico(conteo: Int, minimo: Double, maximo: Double, media: Double, mediana: Double, desviacion: Double)

// Una fila de cada tabla del análisis
final case class FilaNumerica(columna: String, datos: String, resumen: ResumenNumerico)
final case class FilaCategorica(columna: String, valor: String, frecuencia: Int, porcentaje: Double)
final case class FilaAtipicos(columna: String, limiteInferior: Double, limiteSuperior: Double, cantidad: Int, ejemplo: String)

final case class AnalisisDatos(numericas: List[FilaNumerica], categoricas: List[FilaCategorica], atipicos: List[FilaAtipicos])
