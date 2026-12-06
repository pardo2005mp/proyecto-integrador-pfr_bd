package models

// Fila del CSV tal como viene: todo en String y con los espacios de relleno.
// Por ahora solo las 13 columnas que usan las reglas del avance 1.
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
    belongsToCollection: String
)
