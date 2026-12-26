package utils

import io.circe.{Decoder, Json}
import io.circe.parser.parse
import models.{Coleccion, Genero, Idioma, Pais}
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

  given Decoder[Genero] = Decoder.forProduct2[Genero, Int, String]("id", "name")(Genero.apply)
  given Decoder[Idioma] = Decoder.forProduct2[Idioma, String, String]("iso_639_1", "name")(Idioma.apply)
  given Decoder[Coleccion] = Decoder.forProduct2[Coleccion, Int, String]("id", "name")(Coleccion.apply)
  given Decoder[Pais] = Decoder.forProduct2[Pais, String, String]("iso_3166_1", "name")(Pais.apply)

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

  // Vacío = la película no tiene saga -> Right(None). Cortado -> Left.
  def validarColeccion(texto: String): Either[String, Option[Coleccion]] =
    val limpio = Option(texto).map(_.trim).getOrElse("")
    if limpio.isEmpty then Right(None)
    else
      analizarJson(limpio).flatMap { json =>
        json.as[Coleccion].map(Some(_)).left.map(_ => "belongs_to_collection sin id o name válidos")
      }

  private def decodificarLista[A: Decoder](texto: String, columna: String): Either[String, List[A]] =
    val limpio = Option(texto).map(_.trim).getOrElse("")
    if limpio.isEmpty then Left(s"$columna vacío")
    else
      analizarJson(limpio).flatMap { json =>
        json.as[List[A]].left.map(_ => s"$columna no es un arreglo con la estructura esperada")
      }
