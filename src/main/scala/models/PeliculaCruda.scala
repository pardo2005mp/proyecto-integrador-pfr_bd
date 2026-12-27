package models

// Fila del CSV tal como viene: todo en String y con los espacios de relleno.
// Las 13 primeras son las que usan las reglas del avance 1. Las demás se agregaron
// en el avance 2 para armar la Pelicula; tienen "" por defecto para que la colección
// de prueba del avance 1 siga igual.
// Proyecto completo: también se guardan production_companies, keywords, cast y crew.
// ratings no se guarda aquí (hasta 4 MB por fila): se lee aparte al exportar.
final case class PeliculaCruda(
    id: String,
    imdbId: String,
    title: String,
    releaseDate: String,
    runtime: String,
    budget: String,
    revenue: String,
    voteAverage: String,
    voteCount: String,
    status: String,
    genres: String,
    spokenLanguages: String,
    belongsToCollection: String,
    originalTitle: String = "",
    originalLanguage: String = "",
    overview: String = "",
    tagline: String = "",
    homepage: String = "",
    posterPath: String = "",
    popularity: String = "",
    adult: String = "",
    video: String = "",
    productionCountries: String = "",
    productionCompanies: String = "",
    keywords: String = "",
    cast: String = "",
    crew: String = ""
)
