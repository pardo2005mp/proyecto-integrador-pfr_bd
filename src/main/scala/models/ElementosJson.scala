package models

// Lo que sacamos de las columnas JSON (solo los campos que necesitamos)

// genres: {'id': 35, 'name': 'Comedy'}
final case class Genero(id: Int, nombre: String)

// spoken_languages: {'iso_639_1': 'en', 'name': 'English'}
final case class Idioma(codigoIso: String, nombre: String)

// belongs_to_collection. Las rutas de las imágenes se agregaron para el proyecto completo
final case class Coleccion(id: Int, nombre: String, posterPath: Option[String] = None, backdropPath: Option[String] = None)

// production_countries: {'iso_3166_1': 'GB', 'name': 'United Kingdom'} (avance 2)
final case class Pais(codigoIso: String, nombre: String)

// ---------- Proyecto completo ----------

// production_companies: {'name': 'Handmade Films Ltd.', 'id': 146}
final case class Compania(id: Int, nombre: String)

// keywords: {'id': 502, 'name': 'ambush'}
final case class PalabraClave(id: Int, nombre: String)

// Persona que aparece en cast o en crew (la misma persona puede estar en las dos)
final case class Persona(id: Int, nombre: String, genero: Int, fotoPerfil: Option[String])

// Un elemento de cast: una persona que interpreta un personaje en la película
final case class Actuacion(creditId: String, persona: Persona, castId: Int, personaje: Option[String], orden: Int)

// Un elemento de crew: una persona con un cargo dentro de un departamento
final case class Trabajo(creditId: String, persona: Persona, departamento: String, cargo: String)

// Un elemento de ratings (JSON estándar): {"userId": 92908, "rating": 2.0, "timestamp": 900874462}
final case class Calificacion(userId: Int, rating: Double, timestamp: Long)
