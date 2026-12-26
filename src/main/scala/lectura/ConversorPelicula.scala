package lectura

import models.{Correccion, Descarte, Pelicula, PeliculaCruda, PeliculaLimpia}
import utils.{LimpiezaJson, Validaciones}

// Arma una Pelicula a partir de una fila cruda, usando las reglas del avance 1.
//   Left(Descarte)         -> la fila no sirve (id inválido o sin título)
//   Right(PeliculaLimpia)  -> la película con sus columnas limpias y la lista de lo que se corrigió
//                             (si la lista está vacía, la fila venía bien)
object ConversorPelicula:

  // Motivos generales, los mismos que salen en la tabla del resumen
  val motivoIdInvalido = "id vacío, no numérico o no positivo"
  val motivoSinTitulo = "título nulo o vacío"
  val motivoBudget = "budget en 0 o no numérico -> NULL"
  val motivoRevenue = "revenue en 0 o no numérico -> NULL"
  val motivoFecha = "release_date vacía o inválida -> NULL"
  val motivoDuracion = "runtime vacío o en 0 -> NULL"
  val motivoCalificacion = "vote_average sin votos o fuera de rango -> NULL"
  val motivoEstadoCortado = "status cortado -> se completa"
  val motivoEstadoInvalido = "status vacío o desconocido -> NULL"
  val motivoImdb = "imdb_id vacío o sin formato -> NULL"
  val motivoGeneros = "genres cortado o mal formado -> lista vacía"
  val motivoIdiomas = "spoken_languages cortado o mal formado -> lista vacía"
  val motivoPaises = "production_countries cortado o mal formado -> lista vacía"
  val motivoColeccion = "belongs_to_collection cortado -> sin colección"

  // (regla, motivo) en el orden de la tabla
  val motivosDescarte: List[(String, String)] =
    List("validarId" -> motivoIdInvalido, "normalizarTitulo" -> motivoSinTitulo)

  val motivosCorreccion: List[(String, String)] = List(
    "limpiarBudget" -> motivoBudget,
    "limpiarRevenue" -> motivoRevenue,
    "validarFecha" -> motivoFecha,
    "validarDuracion" -> motivoDuracion,
    "validarCalificacion" -> motivoCalificacion,
    "normalizarEstado" -> motivoEstadoCortado,
    "normalizarEstado" -> motivoEstadoInvalido,
    "validarImdbId" -> motivoImdb,
    "validarGeneros" -> motivoGeneros,
    "validarIdiomas" -> motivoIdiomas,
    "validarPaises" -> motivoPaises,
    "validarColeccion" -> motivoColeccion
  )

  // Resultado de limpiar una columna: el valor que queda y, si hubo que corregir, el porqué
  private final case class Campo[A](valor: A, correccion: Option[Correccion])

  // Primero las reglas que descartan (Either y Try); si pasan, se limpian las demás columnas
  def convertir(cruda: PeliculaCruda): Either[Descarte, PeliculaLimpia] =
    Validaciones
      .validarId(cruda.id)
      .left.map(detalle => Descarte(cruda.id.trim, "validarId", motivoIdInvalido, detalle))
      .flatMap { id =>
        Validaciones
          .normalizarTitulo(cruda.title)
          .toEither
          .left.map(error => Descarte(id.toString, "normalizarTitulo", motivoSinTitulo, error.getMessage))
          .map(titulo => limpiarColumnas(id, titulo, cruda))
      }

  // Cada regla se pasa como función (nombrada o anónima) a conOption, conEither o conLista
  private def limpiarColumnas(id: Int, titulo: String, cruda: PeliculaCruda): PeliculaLimpia =
    val budget = conOption("limpiarBudget", motivoBudget, Validaciones.limpiarBudget, cruda.budget)
    val revenue = conOption("limpiarRevenue", motivoRevenue, Validaciones.limpiarRevenue, cruda.revenue)
    val duracion = conOption("validarDuracion", motivoDuracion, Validaciones.validarDuracion, cruda.runtime)
    val imdbId = conOption("validarImdbId", motivoImdb, Validaciones.validarImdbId, cruda.imdbId)
    val fecha = conEither("validarFecha", motivoFecha, Validaciones.validarFecha, cruda.releaseDate)
    val calificacion = conEither(
      "validarCalificacion",
      motivoCalificacion,
      promedio => Validaciones.validarCalificacion(promedio, cruda.voteCount),
      cruda.voteAverage
    )
    val estado = limpiarEstado(cruda.status)
    val generos = conLista("validarGeneros", motivoGeneros, LimpiezaJson.validarGeneros, cruda.genres)
    val idiomas = conLista("validarIdiomas", motivoIdiomas, LimpiezaJson.validarIdiomas, cruda.spokenLanguages)
    val paises = conLista("validarPaises", motivoPaises, LimpiezaJson.validarPaises, cruda.productionCountries)
    val coleccion =
      conEither("validarColeccion", motivoColeccion, LimpiezaJson.validarColeccion, cruda.belongsToCollection)

    val pelicula = Pelicula(
      id = id,
      imdbId = imdbId.valor,
      title = titulo,
      originalTitle = cruda.originalTitle.trim,
      originalLanguage = textoOpcional(cruda.originalLanguage),
      overview = textoOpcional(cruda.overview),
      tagline = textoOpcional(cruda.tagline),
      homepage = textoOpcional(cruda.homepage),
      posterPath = textoOpcional(cruda.posterPath),
      releaseDate = fecha.valor,
      runtime = duracion.valor,
      budget = budget.valor,
      revenue = revenue.valor,
      popularity = cruda.popularity.trim.toDoubleOption,
      voteAverage = calificacion.valor,
      voteCount = cruda.voteCount.trim.toIntOption,
      status = estado.valor,
      adult = esVerdadero(cruda.adult),
      video = esVerdadero(cruda.video),
      genres = generos.valor,
      spokenLanguages = idiomas.valor,
      productionCountries = paises.valor,
      belongsToCollection = coleccion.valor.flatten
    )
    // flatMap se queda solo con las columnas que sí se corrigieron
    val campos = List(budget, revenue, duracion, imdbId, fecha, calificacion, estado, generos, idiomas, paises, coleccion)
    PeliculaLimpia(pelicula, campos.flatMap(_.correccion))

  // Regla con Option (ej. limpiarBudget): None = dato faltante, queda NULL y se anota
  private def conOption[A](regla: String, motivo: String, aplicar: String => Option[A], texto: String): Campo[Option[A]] =
    val valor = aplicar(texto)
    Campo(valor, Option.when(valor.isEmpty)(Correccion(regla, motivo, s"valor original '${texto.trim}'")))

  // Regla con Either: Left = el campo queda vacío y el mensaje de la regla va como detalle
  private def conEither[A](regla: String, motivo: String, aplicar: String => Either[String, A], texto: String): Campo[Option[A]] =
    val resultado = aplicar(texto)
    Campo(resultado.toOption, resultado.left.toOption.map(detalle => Correccion(regla, motivo, detalle)))

  // Listas JSON: si vienen cortadas quedan vacías (la película no se descarta)
  private def conLista[A](regla: String, motivo: String, aplicar: String => Either[String, List[A]], texto: String): Campo[List[A]] =
    val resultado = aplicar(texto)
    Campo(resultado.getOrElse(Nil), resultado.left.toOption.map(detalle => Correccion(regla, motivo, detalle)))

  // status: si venía cortado ("Post Pro") se completa; si está vacío o no se reconoce queda NULL
  private def limpiarEstado(texto: String): Campo[Option[String]] =
    Validaciones.normalizarEstado(texto) match
      case Right(estado) if estado == texto.trim => Campo(Some(estado), None)
      case Right(estado) =>
        Campo(Some(estado), Some(Correccion("normalizarEstado", motivoEstadoCortado, s"'${texto.trim}' -> '$estado'")))
      case Left(detalle) => Campo(None, Some(Correccion("normalizarEstado", motivoEstadoInvalido, detalle)))

  // Columnas de texto sin regla: solo se quita el relleno; vacío -> None
  private def textoOpcional(texto: String): Option[String] =
    Option(texto).map(_.trim).filter(_.nonEmpty)

  // adult y video vienen como "True" / "False"
  private def esVerdadero(texto: String): Boolean =
    texto.trim.equalsIgnoreCase("True")
