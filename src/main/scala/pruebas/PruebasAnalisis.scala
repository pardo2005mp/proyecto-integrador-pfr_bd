package pruebas

import analisis.Estadisticas
import exportacion.GeneradorSql
import models.ResumenNumerico

// Pruebas de PFR-04 (estadística descriptiva) y PFR-05 (texto del script SQL).
// Los casos son construidos y se pueden comprobar a mano.
// Se corre con: sbt "runMain pruebas.PruebasAnalisis"
object PruebasAnalisis:

  import PruebasReglas.{cumple, igual, mostrar}

  def main(args: Array[String]): Unit =
    val casos = casosEstadisticas ++ casosSql
    casos.foreach(mostrar)
    val fallidos = casos.filterNot(_.aprobado)
    println(s"\n${casos.size} comprobaciones: ${casos.size - fallidos.size} correctas, ${fallidos.size} fallidas")
    assert(fallidos.isEmpty, s"Fallaron: ${fallidos.map(caso => s"${caso.funcion}(${caso.entrada})").mkString("; ")}")

  // Redondeo para comparar números con decimales
  private def redondear(numero: Double): Double = math.rint(numero * 1000) / 1000

  def casosEstadisticas: List[CasoPrueba] =
    // Media 5; desviaciones al cuadrado: 9 + 1 + 1 + 1 + 0 + 0 + 4 + 16 = 32; muestral = raíz(32 / 7) = 2,138
    val ejemplo = List(2.0, 4.0, 4.0, 4.0, 5.0, 5.0, 7.0, 9.0)
    List(
      igual("media", "1, 2, 3, 4", Estadisticas.media(List(1.0, 2.0, 3.0, 4.0)), Some(2.5)),
      igual("media", "lista vacía", Estadisticas.media(Nil), None),
      igual("percentil", "mediana de 1, 2, 3, 4 (entre 2 y 3)", Estadisticas.percentil(Vector(1.0, 2.0, 3.0, 4.0), 0.5), Some(2.5)),
      igual(
        "resumir",
        "2, 4, 4, 4, 5, 5, 7, 9 (conteo, mín., máx., media, mediana, desviación muestral)",
        Estadisticas.resumir(ejemplo).map(r => r.copy(desviacion = redondear(r.desviacion))),
        Some(ResumenNumerico(8, 2.0, 9.0, 5.0, 4.5, 2.138))
      ),
      igual("resumir", "lista vacía", Estadisticas.resumir(Nil), None),
      igual(
        "atipicos",
        "1, 2, 3, 4, 100: Q1 = 2, Q3 = 4, rango normal [-1, 7]",
        Estadisticas.atipicos(List(1.0, 2.0, 3.0, 4.0, 100.0)).map(a => (a.limiteInferior, a.limiteSuperior, a.valores)),
        Some((-1.0, 7.0, List(100.0)))
      ),
      igual(
        "frecuencias",
        "a, b, a",
        Estadisticas.frecuencias(List("a", "b", "a")).map((valor, cantidad, porcentaje) => (valor, cantidad, redondear(porcentaje))),
        List(("a", 2, 66.667), ("b", 1, 33.333))
      )
    )

  def casosSql: List[CasoPrueba] =
    List(
      igual("literal", "celda vacía", GeneradorSql.literal("", esNumero = false), Right("NULL")),
      igual("literal", "Ocean's Eleven (apóstrofo)", GeneradorSql.literal("Ocean's Eleven", esNumero = false), Right("'Ocean''s Eleven'")),
      igual("literal", "texto con barra invertida C:\\datos", GeneradorSql.literal("C:\\datos", esNumero = false), Right("'C:\\\\datos'")),
      igual("literal", "número 8.5", GeneradorSql.literal("8.5", esNumero = true), Right("8.5")),
      cumple("literal", "'12a' en una columna numérica", GeneradorSql.literal("12a", esNumero = true))(_.isLeft),
      igual(
        "insert",
        "genero con dos filas",
        GeneradorSql.insert("genero", List("id", "name"), List(List("12", "Adventure"), List("35", "Comedy"))),
        Right("INSERT INTO genero (id, name) VALUES\n(12, 'Adventure'),\n(35, 'Comedy');\n")
      ),
      cumple(
        "insert",
        "fila con menos valores que columnas [construida]",
        GeneradorSql.insert("genero", List("id", "name"), List(List("12")))
      )(_.isLeft)
    )
