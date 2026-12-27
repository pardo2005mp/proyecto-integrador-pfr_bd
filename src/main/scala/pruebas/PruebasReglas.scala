package pruebas

import controllers.PeliculaController
import models.{Coleccion, Genero, Idioma}
import utils.{LimpiezaJson, Validaciones}

import java.time.LocalDate
import scala.util.Success

// Un caso: qué función, con qué entrada, qué salió y si pasó
final case class CasoPrueba(funcion: String, entrada: String, obtenido: Any, aprobado: Boolean)

// Pruebas de cada regla con valores reales del dataset y de toda la colección.
// Se corre con: sbt "runMain pruebas.PruebasReglas"
object PruebasReglas:

  import DatosPrueba.*

  def main(args: Array[String]): Unit =
    val casos = casosIndividuales ++ casosColeccion
    casos.foreach(mostrar)
    val fallidos = casos.filterNot(_.aprobado)
    println(s"\n${casos.size} comprobaciones: ${casos.size - fallidos.size} correctas, ${fallidos.size} fallidas")
    assert(fallidos.isEmpty, s"Fallaron: ${fallidos.map(caso => s"${caso.funcion}(${caso.entrada})").mkString("; ")}")

  // Pruebas de cada función (entrada válida e inválida)
  val casosIndividuales: List[CasoPrueba] = List(
    // validarId (Either)
    igual("validarId", s"${describir(lockStock.id)} [id 100]", Validaciones.validarId(lockStock.id), Right(100)),
    igual(
      "validarId",
      "\"1963-07-31\" [valor que queda en la posición de id al leer por líneas el registro 108869, partido por un salto de línea en overview]",
      Validaciones.validarId("1963-07-31"),
      Left("id no numérico: '1963-07-31'")
    ),
    igual("validarId", "\"\" [construida]", Validaciones.validarId(""), Left("id vacío")),

    // normalizarTitulo (Try)
    igual(
      "normalizarTitulo",
      s"${describir(lockStock.title)} [id 100]",
      Validaciones.normalizarTitulo(lockStock.title),
      Success("Lock, Stock and Two Smoking Barrels")
    ),
    igual(
      "normalizarTitulo",
      s"${describir(lAntisemite.title)} [id 101352]",
      Validaciones.normalizarTitulo(lAntisemite.title),
      Success("L'Antisémite")
    ),
    cumple("normalizarTitulo", "null [construida]", Validaciones.normalizarTitulo(null))(_.isFailure),
    cumple("normalizarTitulo", "\"   \" [construida]", Validaciones.normalizarTitulo("   "))(_.isFailure),

    // limpiarBudget y limpiarRevenue (Option)
    igual("limpiarBudget", s"${describir(lockStock.budget)} [id 100]", Validaciones.limpiarBudget(lockStock.budget), Some(1350000L)),
    igual("limpiarBudget", s"${describir(myAvatarAndMe.budget)} [id 100287]", Validaciones.limpiarBudget(myAvatarAndMe.budget), None),
    igual("limpiarRevenue", s"${describir(lockStock.revenue)} [id 100]", Validaciones.limpiarRevenue(lockStock.revenue), Some(3897569L)),
    igual("limpiarRevenue", s"${describir(lAntisemite.revenue)} [id 101352]", Validaciones.limpiarRevenue(lAntisemite.revenue), None),

    // validarFecha (Either)
    igual(
      "validarFecha",
      s"${describir(lockStock.releaseDate)} [id 100]",
      Validaciones.validarFecha(lockStock.releaseDate),
      Right(LocalDate.of(1998, 3, 5))
    ),
    igual("validarFecha", s"${describir(endeavour.releaseDate)} [id 118013]", Validaciones.validarFecha(endeavour.releaseDate), Left("fecha vacía")),
    igual(
      "validarFecha",
      "\"05/03/1998\" [construida, ejemplo de la guía]",
      Validaciones.validarFecha("05/03/1998"),
      Left("fecha inválida: '05/03/1998'")
    ),

    // validarDuracion (Option)
    igual("validarDuracion", s"${describir(lockStock.runtime)} [id 100]", Validaciones.validarDuracion(lockStock.runtime), Some(105)),
    igual("validarDuracion", s"${describir(myAvatarAndMe.runtime)} [id 100287]", Validaciones.validarDuracion(myAvatarAndMe.runtime), None),
    igual("validarDuracion", s"${describir(aurinkotuuli.runtime)} [id 139909]", Validaciones.validarDuracion(aurinkotuuli.runtime), None),

    // validarCalificacion (Either)
    igual(
      "validarCalificacion",
      s"(${describir(lockStock.voteAverage)}, ${describir(lockStock.voteCount)}) [id 100]",
      Validaciones.validarCalificacion(lockStock.voteAverage, lockStock.voteCount),
      Right(7.5)
    ),
    igual(
      "validarCalificacion",
      s"(${describir(myAvatarAndMe.voteAverage)}, ${describir(myAvatarAndMe.voteCount)}) [id 100287]",
      Validaciones.validarCalificacion(myAvatarAndMe.voteAverage, myAvatarAndMe.voteCount),
      Left("sin votos: el 0 no es una calificación real")
    ),
    igual(
      "validarCalificacion",
      "(\"12.5\", \"10\") [construida]",
      Validaciones.validarCalificacion("12.5", "10"),
      Left("vote_average fuera de rango [0, 10]: '12.5'")
    ),

    // normalizarEstado (Either)
    igual("normalizarEstado", s"${describir(lockStock.status)} [id 100]", Validaciones.normalizarEstado(lockStock.status), Right("Released")),
    igual("normalizarEstado", s"${describir(fromAbove.status)} [id 106136]", Validaciones.normalizarEstado(fromAbove.status), Right("Post Production")),
    igual(
      "normalizarEstado",
      s"${describir(studentOfTheYear.status)} [id 138122]",
      Validaciones.normalizarEstado(studentOfTheYear.status),
      Right("In Production")
    ),
    igual(
      "normalizarEstado",
      s"${describir(taallaPohjantahdenAllaII.status)} [id 103751]",
      Validaciones.normalizarEstado(taallaPohjantahdenAllaII.status),
      Left("estado vacío")
    ),
    igual(
      "normalizarEstado",
      "\"P\" [construida]",
      Validaciones.normalizarEstado("P"),
      Left("estado ambiguo: 'P' (Planned, Post Production)")
    ),

    // validarImdbId (Option)
    igual("validarImdbId", s"${describir(lockStock.imdbId)} [id 100]", Validaciones.validarImdbId(lockStock.imdbId), Some("tt0120735")),
    igual("validarImdbId", s"${describir(endeavour.imdbId)} [id 118013]", Validaciones.validarImdbId(endeavour.imdbId), None),

    // validarGeneros (Either, JSON)
    igual(
      "validarGeneros",
      s"${describir(lockStock.genres)} [id 100]",
      LimpiezaJson.validarGeneros(lockStock.genres),
      Right(List(Genero(35, "Comedy"), Genero(80, "Crime")))
    ),
    igual(
      "validarGeneros",
      s"${describir(taallaPohjantahdenAllaII.genres)} [id 103751, arreglo vacío]",
      LimpiezaJson.validarGeneros(taallaPohjantahdenAllaII.genres),
      Right(Nil)
    ),
    cumple(
      "validarGeneros",
      s"${describir(nazisAtTheCenterOfTheEarth.genres)} [id 100089, cortado]",
      LimpiezaJson.validarGeneros(nazisAtTheCenterOfTheEarth.genres)
    )(_.isLeft),

    // validarIdiomas (Either, JSON)
    igual(
      "validarIdiomas",
      s"${describir(lockStock.spokenLanguages)} [id 100]",
      LimpiezaJson.validarIdiomas(lockStock.spokenLanguages),
      Right(List(Idioma("en", "English")))
    ),
    cumple(
      "validarIdiomas",
      s"${describir(farewellToTheSummerLight.spokenLanguages)} [id 105833, cortado]",
      LimpiezaJson.validarIdiomas(farewellToTheSummerLight.spokenLanguages)
    )(_.isLeft),

    // validarColeccion (Either + Option, JSON)
    igual(
      "validarColeccion",
      s"${describir(lockStock.belongsToCollection)} [id 100, sin colección]",
      LimpiezaJson.validarColeccion(lockStock.belongsToCollection),
      Right(None)
    ),
    igual(
      "validarColeccion",
      s"${describir(dumbAndDumberTo.belongsToCollection)} [id 100042]",
      LimpiezaJson.validarColeccion(dumbAndDumberTo.belongsToCollection),
      // Proyecto completo: Coleccion también guarda las rutas de las imágenes
      Right(Some(Coleccion(96665, "Dumb and Dumber Collection", Some("/fdB86tl7SKIBWZzm0CbrYjOdE1K.jpg"), Some("/saUnj5K6buVafDfLfTozDH2eqdC.jpg"))))
    ),
    cumple(
      "validarColeccion",
      s"${describir(battlestarGalacticaThePlan.belongsToCollection)} [id 105077, cortado]",
      LimpiezaJson.validarColeccion(battlestarGalacticaThePlan.belongsToCollection)
    )(_.isLeft),

    // convertirLiteralPython (pedazos reales de cast y keywords)
    igual(
      "convertirLiteralPython",
      "elemento de cast [id 100] con apóstrofos dentro de comillas dobles",
      LimpiezaJson.convertirLiteralPython(
        "{'cast_id': 24, 'character': \"'Hatchet' Harry Lonsdale\", 'credit_id': '52fe4217c3a36847f800362b', " +
          "'gender': 0, 'id': 989, 'name': 'P.H. Moriarty', 'order': 9, 'profile_path': '/m9CqdPkzxVgOEMSdBCX0LqECNzu.jpg'}"
      ),
      "{\"cast_id\": 24, \"character\": \"'Hatchet' Harry Lonsdale\", \"credit_id\": \"52fe4217c3a36847f800362b\", " +
        "\"gender\": 0, \"id\": 989, \"name\": \"P.H. Moriarty\", \"order\": 9, \"profile_path\": \"/m9CqdPkzxVgOEMSdBCX0LqECNzu.jpg\"}"
    ),
    igual(
      "convertirLiteralPython",
      "elemento de cast [id 100] con None",
      LimpiezaJson.convertirLiteralPython(
        "{'cast_id': 23, 'character': 'Little Chris', 'credit_id': '52fe4217c3a36847f8003627', " +
          "'gender': 2, 'id': 988, 'name': 'Peter McNicholl', 'order': 13, 'profile_path': None}"
      ),
      "{\"cast_id\": 23, \"character\": \"Little Chris\", \"credit_id\": \"52fe4217c3a36847f8003627\", " +
        "\"gender\": 2, \"id\": 988, \"name\": \"Peter McNicholl\", \"order\": 13, \"profile_path\": null}"
    ),
    igual(
      "convertirLiteralPython",
      "elemento de keywords [id 107246] con escape \\xa0 de Python",
      LimpiezaJson.convertirLiteralPython("{'id': 173244, 'name': 'waiterss\\xa0'}"),
      "{\"id\": 173244, \"name\": \"waiterss\\u00a0\"}"
    ),

    // validarDuplicado y marcarDuplicados (Either)
    igual("validarDuplicado", s"(${describir(lockStock.id)}, Set()) [id 100]", Validaciones.validarDuplicado(lockStock.id, Set.empty), Right("100")),
    igual(
      "validarDuplicado",
      s"(${describir(unicornCityRepetida.id)}, Set(\"102051\")) [línea 53]",
      Validaciones.validarDuplicado(unicornCityRepetida.id, Set("102051")),
      Left("id 102051 repetido")
    ),
    igual(
      "marcarDuplicados",
      "ids de las líneas 52, 53 y 2 [102051, 102051, 100]",
      Validaciones.marcarDuplicados(List(unicornCity.id, unicornCityRepetida.id, lockStock.id)),
      List(Right("102051"), Left("id 102051 repetido"), Right("100"))
    )
  )

  // Pruebas sobre toda la colección (PFR-02)

  // (válidos, inválidos) esperados, sacados aparte revisando las 19 filas de data/muestra.csv
  private val conteosEsperados: Map[String, (Int, Int)] = Map(
    "validarId" -> (19, 0),
    "normalizarTitulo" -> (19, 0),
    "limpiarBudget" -> (4, 15),
    "limpiarRevenue" -> (3, 16),
    "validarFecha" -> (17, 2),
    "validarDuracion" -> (15, 4),
    "validarCalificacion" -> (16, 3),
    "normalizarEstado" -> (18, 1),
    "validarImdbId" -> (18, 1),
    "validarGeneros" -> (17, 2),
    "validarIdiomas" -> (17, 2),
    "validarColeccion" -> (17, 2),
    "validarDuplicado" -> (18, 1)
  )

  def casosColeccion: List[CasoPrueba] =
    val resumen = PeliculaController.validarColeccion(DatosPrueba.coleccion)
    val conteosPorRegla = resumen.resultadosPorRegla.map { resultado =>
      igual(
        s"conteo ${resultado.nombre}",
        s"colección de ${resumen.totalRegistros} registros (válidos, inválidos)",
        Some((resultado.validos, resultado.invalidos)),
        conteosEsperados.get(resultado.nombre)
      )
    }
    conteosPorRegla ++ List(
      igual("reglas aplicadas", "catálogo del controlador", resumen.resultadosPorRegla.size, 13),
      cumple("total por regla", "válidos + inválidos = tamaño de la colección", resumen.resultadosPorRegla.map(_.total))(
        _.forall(_ == DatosPrueba.coleccion.size)
      ),
      igual(
        "registros sin fallos",
        "ids que cumplen las 13 reglas",
        resumen.detalles.filter(_.fallos.isEmpty).map(_.id),
        List("100", "100042", "155")
      )
    )

  // Auxiliares (también los usa PruebasLimpieza)

  // Compara con el valor esperado
  def igual[A](funcion: String, entrada: String, obtenido: A, esperado: A): CasoPrueba =
    CasoPrueba(funcion, entrada, obtenido, obtenido == esperado)

  // Revisa con una condición (para Failure y Left)
  def cumple[A](funcion: String, entrada: String, obtenido: A)(condicion: A => Boolean): CasoPrueba =
    CasoPrueba(funcion, entrada, obtenido, condicion(obtenido))

  def mostrar(caso: CasoPrueba): Unit =
    val marca = if caso.aprobado then "[OK]   " else "[FALLA]"
    println(s"$marca ${caso.funcion}")
    println(s"        entrada:   ${caso.entrada}")
    println(s"        resultado: ${caso.obtenido}")

  // Muestra el relleno como "N espacios" y acorta los JSON largos
  private def describir(texto: String): String =
    Option(texto) match
      case None => "null"
      case Some(valor) =>
        val sinRelleno = valor.stripTrailing()
        val espacios = valor.length - sinRelleno.length
        val visible =
          if sinRelleno.length > 70 then s"${sinRelleno.take(45)} … ${sinRelleno.takeRight(20)}" else sinRelleno
        val comillas = s"\"$visible\""
        if espacios == 0 then comillas
        else if sinRelleno.isEmpty then s"$espacios espacios"
        else s"$comillas + $espacios espacios"
