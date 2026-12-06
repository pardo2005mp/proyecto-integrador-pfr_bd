package controllers

import models.{DetalleRegistro, PeliculaCruda, ReglaValidacion, ResultadoRegla, ResumenValidacion}
import utils.{LimpiezaJson, Validaciones}

object PeliculaController:

  // Todas las reglas del avance; cada una recibe una función anónima
  val reglas: List[ReglaValidacion] = List(
    ReglaValidacion.conEither("validarId", "id")(pelicula => Validaciones.validarId(pelicula.id)),
    ReglaValidacion.conTry("normalizarTitulo", "title")(pelicula => Validaciones.normalizarTitulo(pelicula.title)),
    ReglaValidacion.conOption("limpiarBudget", "budget", "0 o no numérico: dato faltante (NULL)")(
      pelicula => Validaciones.limpiarBudget(pelicula.budget)
    ),
    ReglaValidacion.conOption("limpiarRevenue", "revenue", "0 o no numérico: dato faltante (NULL)")(
      pelicula => Validaciones.limpiarRevenue(pelicula.revenue)
    ),
    ReglaValidacion.conEither("validarFecha", "release_date")(pelicula => Validaciones.validarFecha(pelicula.releaseDate)),
    ReglaValidacion.conOption("validarDuracion", "runtime", "0 o vacío: duración desconocida (NULL)")(
      pelicula => Validaciones.validarDuracion(pelicula.runtime)
    ),
    ReglaValidacion.conEither("validarCalificacion", "vote_average")(
      pelicula => Validaciones.validarCalificacion(pelicula.voteAverage, pelicula.voteCount)
    ),
    ReglaValidacion.conEither("normalizarEstado", "status")(pelicula => Validaciones.normalizarEstado(pelicula.status)),
    ReglaValidacion.conOption("validarImdbId", "imdb_id", "vacío o sin formato tt + 7/8 dígitos (NULL)")(
      pelicula => Validaciones.validarImdbId(pelicula.imdbId)
    ),
    ReglaValidacion.conEither("validarGeneros", "genres")(pelicula => LimpiezaJson.validarGeneros(pelicula.genres)),
    ReglaValidacion.conEither("validarIdiomas", "spoken_languages")(
      pelicula => LimpiezaJson.validarIdiomas(pelicula.spokenLanguages)
    ),
    ReglaValidacion.conEither("validarColeccion", "belongs_to_collection")(
      pelicula => LimpiezaJson.validarColeccion(pelicula.belongsToCollection)
    ),
    // Duplicados necesita ver toda la colección
    ReglaValidacion.sobreColeccion("validarDuplicado", "id", "Either")(
      coleccion => Validaciones.marcarDuplicados(coleccion.map(_.id))
    )
  )

  // Aplica todas las reglas y arma el resumen
  def validarColeccion(coleccion: List[PeliculaCruda]): ResumenValidacion =
    // Una lista de resultados por cada regla
    val resultadosPorRegla: List[List[Either[String, String]]] =
      reglas.map(regla => regla.evaluar(coleccion))

    val conteos: List[ResultadoRegla] =
      reglas.zip(resultadosPorRegla).map((regla, resultados) => contarRegla(regla, resultados))

    // transpose los voltea: una lista por cada película
    val detalles: List[DetalleRegistro] =
      coleccion.zip(resultadosPorRegla.transpose).map((pelicula, resultados) => describirRegistro(pelicula, resultados))

    ResumenValidacion(coleccion.size, conteos, detalles)

  // Cuenta válidos (Right) e inválidos (Left) con foldLeft
  private def contarRegla(regla: ReglaValidacion, resultados: List[Either[String, String]]): ResultadoRegla =
    val (validos, invalidos) = resultados.foldLeft((0, 0)) {
      case ((validosAcumulados, invalidosAcumulados), Right(_)) => (validosAcumulados + 1, invalidosAcumulados)
      case ((validosAcumulados, invalidosAcumulados), Left(_))  => (validosAcumulados, invalidosAcumulados + 1)
    }
    ResultadoRegla(regla.nombre, regla.columna, regla.tipo, validos, invalidos)

  // Junta los motivos de las reglas que falló la película (flatMap descarta los Right)
  private def describirRegistro(pelicula: PeliculaCruda, resultados: List[Either[String, String]]): DetalleRegistro =
    val fallos = reglas.zip(resultados).flatMap { (regla, resultado) =>
      resultado.left.toOption.map(motivo => s"${regla.nombre}: $motivo")
    }
    val titulo = Validaciones.normalizarTitulo(pelicula.title).getOrElse("(sin título)")
    DetalleRegistro(pelicula.id.trim, titulo, fallos)
