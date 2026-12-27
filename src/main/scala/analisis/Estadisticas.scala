package analisis

import models.ResumenNumerico

// PFR-04: estadística descriptiva con funciones puras (sin librerías ni bucles)
object Estadisticas:

  def media(valores: List[Double]): Option[Double] =
    Option.when(valores.nonEmpty)(valores.sum / valores.size)

  // Valor en la posición p (0 a 1) de la lista ordenada, interpolando entre los dos vecinos
  def percentil(ordenados: Vector[Double], p: Double): Option[Double] =
    Option.when(ordenados.nonEmpty) {
      val posicion = p * (ordenados.size - 1)
      val abajo = posicion.toInt
      val arriba = (abajo + 1).min(ordenados.size - 1)
      ordenados(abajo) + (ordenados(arriba) - ordenados(abajo)) * (posicion - abajo)
    }

  def desviacion(valores: List[Double]): Option[Double] =
    media(valores).filter(_ => valores.size > 1).map { promedio =>
      math.sqrt(valores.map(valor => math.pow(valor - promedio, 2)).sum / (valores.size - 1))
    }

  def resumir(valores: List[Double]): Option[ResumenNumerico] =
    val ordenados = valores.sorted.toVector
    media(valores).flatMap { promedio =>
      percentil(ordenados, 0.5).map { mediana =>
        ResumenNumerico(valores.size, ordenados.head, ordenados.last, promedio, mediana, desviacion(valores).getOrElse(0.0))
      }
    }

  // Atípicos con el rango intercuartílico: fuera de [Q1 - 1,5·RIC, Q3 + 1,5·RIC]
  final case class Atipicos(limiteInferior: Double, limiteSuperior: Double, valores: List[Double])

  def atipicos(valores: List[Double]): Option[Atipicos] =
    val ordenados = valores.sorted.toVector
    percentil(ordenados, 0.25).flatMap { q1 =>
      percentil(ordenados, 0.75).map { q3 =>
        val ric = q3 - q1
        val (inferior, superior) = (q1 - 1.5 * ric, q3 + 1.5 * ric)
        Atipicos(inferior, superior, valores.filter(valor => valor < inferior || valor > superior))
      }
    }

  // Frecuencia y porcentaje de cada valor, de la más común a la menos común (empates por orden alfabético)
  def frecuencias[A](valores: List[A]): List[(A, Int, Double)] =
    valores
      .groupBy(identity)
      .map((valor, apariciones) => (valor, apariciones.size, 100.0 * apariciones.size / valores.size))
      .toList
      .sortBy((valor, cantidad, _) => (-cantidad, valor.toString))
