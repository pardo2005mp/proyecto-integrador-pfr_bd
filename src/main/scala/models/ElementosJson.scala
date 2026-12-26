package models

// Lo que sacamos de las columnas JSON (solo los campos que necesitamos)

// genres: {'id': 35, 'name': 'Comedy'}
final case class Genero(id: Int, nombre: String)

// spoken_languages: {'iso_639_1': 'en', 'name': 'English'}
final case class Idioma(codigoIso: String, nombre: String)

// belongs_to_collection (no guardamos poster_path ni backdrop_path)
final case class Coleccion(id: Int, nombre: String)

// production_countries: {'iso_3166_1': 'GB', 'name': 'United Kingdom'} (avance 2)
final case class Pais(codigoIso: String, nombre: String)
