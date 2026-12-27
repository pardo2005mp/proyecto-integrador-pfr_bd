package analisis

import models.{AnalisisDatos, FilaAtipicos, FilaCategorica, FilaNumerica, LecturaCsv, Pelicula, PeliculaCruda}

// PFR-04: describe los datos antes de la limpieza (crudos: las 3 480 filas completas del CSV, con
// duplicados y ceros) y después (depurados: las 3 402 películas limpias, sin los valores que quedaron NULL)
object AnalisisDescriptivo:

  // (columna, valor en la fila cruda, valor en la película limpia)
  private val columnasNumericas: List[(String, PeliculaCruda => String, Pelicula => Option[Double])] = List(
    ("budget", _.budget, _.budget.map(_.toDouble)),
    ("revenue", _.revenue, _.revenue.map(_.toDouble)),
    ("runtime", _.runtime, _.runtime.map(_.toDouble)),
    ("popularity", _.popularity, _.popularity),
    ("vote_average", _.voteAverage, _.voteAverage),
    ("vote_count", _.voteCount, _.voteCount.map(_.toDouble))
  )

  def analizar(lectura: LecturaCsv, peliculas: List[Pelicula]): AnalisisDatos =
    AnalisisDatos(numericas(lectura.filas, peliculas), categoricas(lectura.filas, peliculas), atipicos(peliculas))

  // En los crudos cuenta todo lo que se puede leer como número (también los 0 y las filas repetidas)
  private def numericas(crudas: List[PeliculaCruda], peliculas: List[Pelicula]): List[FilaNumerica] =
    columnasNumericas.flatMap { (columna, cruda, depurada) =>
      val crudos = crudas.flatMap(fila => cruda(fila).trim.toDoubleOption)
      val depurados = peliculas.flatMap(depurada)
      List("crudos" -> crudos, "depurados" -> depurados).flatMap { (datos, valores) =>
        Estadisticas.resumir(valores).map(resumen => FilaNumerica(columna, datos, resumen))
      }
    }

  private def categoricas(crudas: List[PeliculaCruda], peliculas: List[Pelicula]): List[FilaCategorica] =
    val total = peliculas.size
    val estadoCrudo = Estadisticas.frecuencias(crudas.map(fila => Some(fila.status.trim).filter(_.nonEmpty).getOrElse("(vacío)")))
    val estadoDepurado = Estadisticas.frecuencias(peliculas.map(_.status.getOrElse("NULL")))
    val idiomas = Estadisticas.frecuencias(peliculas.map(_.originalLanguage.getOrElse("NULL")))
    val decadas = Estadisticas.frecuencias(peliculas.map(_.releaseDate.map(fecha => s"${fecha.getYear / 10 * 10}s").getOrElse("NULL")))
    // Un género por película se cuenta una vez; el porcentaje es sobre las 3 402 películas
    val generos = Estadisticas
      .frecuencias(peliculas.flatMap(_.genres.map(_.nombre).distinct))
      .map((genero, cantidad, _) => (genero, cantidad, 100.0 * cantidad / total))
    def filas(columna: String, lista: List[(String, Int, Double)], maximo: Int): List[FilaCategorica] =
      lista.take(maximo).map((valor, cantidad, porcentaje) => FilaCategorica(columna, valor, cantidad, porcentaje))
    filas("status (crudo)", estadoCrudo, 10) ++ filas("status (depurado)", estadoDepurado, 10) ++
      filas("original_language", idiomas, 5) ++ filas("genres", generos, 5) ++
      filas("década de estreno", decadas.sortBy((decada, _, _) => decada), 20)

  // Atípicos de las películas depuradas con el rango intercuartílico; el ejemplo es el valor más extremo
  private def atipicos(peliculas: List[Pelicula]): List[FilaAtipicos] =
    columnasNumericas.flatMap { (columna, _, depurada) =>
      val conValor = peliculas.flatMap(pelicula => depurada(pelicula).map(valor => (pelicula, valor)))
      Estadisticas.atipicos(conValor.map(_._2)).map { rango =>
        val fuera = conValor.filter((_, valor) => valor < rango.limiteInferior || valor > rango.limiteSuperior)
        val ejemplo = fuera.maxByOption((_, valor) => math.abs(valor - (rango.limiteInferior + rango.limiteSuperior) / 2))
        FilaAtipicos(
          columna,
          rango.limiteInferior,
          rango.limiteSuperior,
          fuera.size,
          ejemplo.map((pelicula, valor) => s"${pelicula.title} (id ${pelicula.id}): ${formato(valor)}").getOrElse("-")
        )
      }
    }

  // Sin decimales si el número es entero o grande (montos en dólares); si no, con dos decimales
  def formato(numero: Double): String =
    if numero == math.rint(numero) || math.abs(numero) >= 1000 then f"$numero%.0f" else f"$numero%.2f"
