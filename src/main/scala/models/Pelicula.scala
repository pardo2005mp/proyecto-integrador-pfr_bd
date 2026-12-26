package models

import java.time.LocalDate

// Película ya limpia, cada columna con su tipo.
// Option = el dato puede faltar (en la base de datos será NULL).
// No lleva ratings, cast ni crew: en este avance no se procesan.
final case class Pelicula(
    id: Int,
    imdbId: Option[String],
    title: String,
    originalTitle: String,
    originalLanguage: Option[String],
    overview: Option[String],
    tagline: Option[String],
    homepage: Option[String],
    posterPath: Option[String],
    releaseDate: Option[LocalDate],
    runtime: Option[Int],
    budget: Option[Long],
    revenue: Option[Long],
    popularity: Option[Double],
    voteAverage: Option[Double],
    voteCount: Option[Int],
    status: Option[String],
    adult: Boolean,
    video: Boolean,
    genres: List[Genero],
    spokenLanguages: List[Idioma],
    productionCountries: List[Pais],
    belongsToCollection: Option[Coleccion]
)
