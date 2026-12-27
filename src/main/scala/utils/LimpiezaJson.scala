package utils

import io.circe.{Decoder, Json}
import io.circe.parser.parse
import models.{Actuacion, Calificacion, Coleccion, Compania, Genero, Idioma, Pais, PalabraClave, Persona, Trabajo}
import scala.util.matching.Regex

// Reglas para las columnas JSON (genres, spoken_languages, production_countries, belongs_to_collection).
// El CSV trae formato de Python (comillas simples, None, \xa0), así que primero
// se convierte a JSON y después se lee con Circe.
object LimpiezaJson:

  // Cadenas con comillas simples o dobles, y las palabras None/True/False.
  // Avance 2: forma "desenrollada" ([^'\\]* por bloques) para que un texto muy largo
  // no desborde la pila de Java (antes, con unos 2000 caracteres daba StackOverflowError)
  private val patronToken: Regex =
    """'[^'\\]*(?:\\.[^'\\]*)*'|"[^"\\]*(?:\\.[^"\\]*)*"|\bNone\b|\bTrue\b|\bFalse\b""".r

  // Dentro de una cadena: comillas dobles o escapes (\x.., \', \\)
  private val patronEscape: Regex = ("\"|" + """\\(?:x[0-9a-fA-F]{2}|.)""").r

  // Proyecto completo: los nombres pasan por limpiarTexto (hay nombres con un espacio al final)
  given Decoder[Genero] =
    Decoder.forProduct2[Genero, Int, String]("id", "name")((id, nombre) => Genero(id, limpiarTexto(nombre)))
  given Decoder[Idioma] =
    Decoder.forProduct2[Idioma, String, String]("iso_639_1", "name")((codigo, nombre) => Idioma(codigo.trim, limpiarTexto(nombre)))
  given Decoder[Coleccion] =
    Decoder.forProduct4[Coleccion, Int, String, Option[String], Option[String]]("id", "name", "poster_path", "backdrop_path") {
      (id, nombre, poster, fondo) => Coleccion(id, limpiarTexto(nombre), poster, fondo)
    }
  given Decoder[Pais] =
    Decoder.forProduct2[Pais, String, String]("iso_3166_1", "name")((codigo, nombre) => Pais(codigo.trim, limpiarTexto(nombre)))

  // Proyecto completo
  given Decoder[Compania] =
    Decoder.forProduct2[Compania, Int, String]("id", "name")((id, nombre) => Compania(id, limpiarTexto(nombre)))
  given Decoder[PalabraClave] =
    Decoder.forProduct2[PalabraClave, Int, String]("id", "name")((id, nombre) => PalabraClave(id, limpiarTexto(nombre)))

  // character vacío -> None (en el dataset limpio hay 1618 personajes sin nombre)
  given Decoder[Actuacion] =
    Decoder.forProduct8[Actuacion, String, Int, String, Int, Option[String], Int, String, Int](
      "credit_id", "id", "name", "gender", "profile_path", "cast_id", "character", "order"
    ) { (creditId, id, nombre, genero, foto, castId, personaje, orden) =>
      val persona = Persona(id, limpiarTexto(nombre), genero, foto)
      Actuacion(creditId, persona, castId, Some(limpiarTexto(personaje)).filter(_.nonEmpty), orden)
    }

  given Decoder[Trabajo] =
    Decoder.forProduct7[Trabajo, String, Int, String, Int, Option[String], String, String](
      "credit_id", "id", "name", "gender", "profile_path", "department", "job"
    ) { (creditId, id, nombre, genero, foto, departamento, cargo) =>
      Trabajo(creditId, Persona(id, limpiarTexto(nombre), genero, foto), limpiarTexto(departamento), limpiarTexto(cargo))
    }

  // Espacios al inicio y al final, incluido el espacio duro (\u00a0) que String.trim no quita.
  // Ej. la palabra clave 165803 es "telephone call" + espacio duro. Los caracteres de unión (ZWJ)
  // no se tocan: en malayalam son parte de la palabra (2 títulos originales terminan así).
  private val espaciosBorde: Regex = """^[\s\p{Z}]+|[\s\p{Z}]+$""".r

  def limpiarTexto(texto: String): String =
    espaciosBorde.replaceAllIn(Option(texto).getOrElse(""), "")

  given Decoder[Calificacion] =
    Decoder.forProduct3[Calificacion, Int, Double, Long]("userId", "rating", "timestamp")(Calificacion.apply)

  // Se cambia token por token y no todas las comillas de golpe,
  // para no romper textos como "O'Reilly"
  def convertirLiteralPython(texto: String): String =
    patronToken.replaceAllIn(texto, token => Regex.quoteReplacement(convertirToken(token.matched)))

  private def convertirToken(token: String): String = token match
    case "None"  => "null"
    case "True"  => "true"
    case "False" => "false"
    case cadena  => "\"" + convertirInteriorCadena(cadena.substring(1, cadena.length - 1)) + "\""

  // Cambia \' por ', " por \" y \xHH por \u00HH
  private def convertirInteriorCadena(interior: String): String =
    patronEscape.replaceAllIn(
      interior,
      coincidencia =>
        val reemplazo = coincidencia.matched match
          case "\""                               => "\\\""
          case "\\'"                              => "'"
          case escape if escape.startsWith("\\x") => "\\u00" + escape.drop(2)
          case escape                             => escape
        Regex.quoteReplacement(reemplazo)
    )

  // Si el JSON está cortado devuelve Left con el error
  private def analizarJson(texto: String): Either[String, Json] =
    parse(convertirLiteralPython(texto)).left.map(error => s"JSON mal formado (${error.message})")

  // "[]" es válido; una lista cortada (ej. id 100089) da Left
  def validarGeneros(texto: String): Either[String, List[Genero]] =
    decodificarLista[Genero](texto, "genres")

  def validarIdiomas(texto: String): Either[String, List[Idioma]] =
    decodificarLista[Idioma](texto, "spoken_languages")

  // Avance 2. Ej. id 168742 trae "Lao People's Democratic Republic" con apóstrofo
  def validarPaises(texto: String): Either[String, List[Pais]] =
    decodificarLista[Pais](texto, "production_countries")

  // ---------- Proyecto completo: las demás columnas JSON ----------

  def validarCompanias(texto: String): Either[String, List[Compania]] =
    decodificarLista[Compania](texto, "production_companies")

  def validarPalabrasClave(texto: String): Either[String, List[PalabraClave]] =
    decodificarLista[PalabraClave](texto, "keywords")

  def validarReparto(texto: String): Either[String, List[Actuacion]] =
    decodificarLista[Actuacion](texto, "cast")

  def validarEquipo(texto: String): Either[String, List[Trabajo]] =
    decodificarLista[Trabajo](texto, "crew")

  // ratings ya viene en JSON estándar (no hace falta convertir el literal de Python).
  // 489 películas traen un objeto suelto en vez de una lista: se envuelve en una lista.
  def validarCalificaciones(texto: String): Either[String, List[Calificacion]] =
    val limpio = Option(texto).map(_.trim).getOrElse("")
    if limpio.isEmpty then Left("ratings vacío")
    else
      parse(limpio).left.map(error => s"JSON mal formado (${error.message})").flatMap { json =>
        json
          .as[List[Calificacion]]
          .orElse(json.as[Calificacion].map(List(_)))
          .left.map(_ => "ratings no tiene userId, rating y timestamp")
      }

  // Vacío = la película no tiene saga -> Right(None). Cortado -> Left.
  def validarColeccion(texto: String): Either[String, Option[Coleccion]] =
    val limpio = Option(texto).map(_.trim).getOrElse("")
    if limpio.isEmpty then Right(None)
    else
      analizarJson(limpio).flatMap { json =>
        json.as[Coleccion].map(Some(_)).left.map(_ => "belongs_to_collection sin id o name válidos")
      }

  // ---------- Proyecto completo: recuperar lo que sí está completo en una columna cortada ----------
  // El dataset corta las columnas JSON a un ancho fijo (genres a 164 caracteres, cast a 13345...).
  // Los elementos antes del corte están completos, así que no hace falta perder toda la lista.

  // Lista cortada, ej. "[{'id': 16, 'name': 'Animation'}, {'id': 35, 'na": se corta en la última "}"
  // y se cierra con "]". Si así no se puede leer, se prueba con la "}" anterior, y así hacia atrás.
  def recuperarLista[A: Decoder](texto: String): List[A] =
    val limpio = Option(texto).map(_.trim).getOrElse("")
    val cortes = posicionesHaciaAtras(limpio, "}").map(posicion => limpio.take(posicion + 1) + "]")
    primeraQueSirva(cortes, _.as[List[A]].toOption).getOrElse(Nil)

  // belongs_to_collection cortado, ej. "{'id': 10, 'name': 'Star Wars Collection', 'poster_path': '/a.jpg', 'backd":
  // se corta antes del último ", '" (donde empieza otro campo) y se cierra con "}".
  // Sirve si quedan completos al menos id y name; lo que estaba cortado queda en None.
  def recuperarColeccion(texto: String): Option[Coleccion] =
    val limpio = Option(texto).map(_.trim).getOrElse("")
    val cortes = posicionesHaciaAtras(limpio, ", '").map(posicion => limpio.take(posicion) + "}")
    primeraQueSirva(cortes, _.as[Coleccion].toOption)

  // Dónde aparece la marca, de la última a la primera (Iterator: se calculan solo las que se necesitan)
  private def posicionesHaciaAtras(texto: String, marca: String): Iterator[Int] =
    Iterator.iterate(texto.lastIndexOf(marca))(posicion => texto.lastIndexOf(marca, posicion - 1)).takeWhile(_ >= 0)

  // El primer texto que se puede leer como JSON y decodificar
  private def primeraQueSirva[A](textos: Iterator[String], leer: Json => Option[A]): Option[A] =
    textos.flatMap(texto => analizarJson(texto).toOption.flatMap(leer)).nextOption()

  private def decodificarLista[A: Decoder](texto: String, columna: String): Either[String, List[A]] =
    val limpio = Option(texto).map(_.trim).getOrElse("")
    if limpio.isEmpty then Left(s"$columna vacío")
    else
      analizarJson(limpio).flatMap { json =>
        json.as[List[A]].left.map(_ => s"$columna no es un arreglo con la estructura esperada")
      }
