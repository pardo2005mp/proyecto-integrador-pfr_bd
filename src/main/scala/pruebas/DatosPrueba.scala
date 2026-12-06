package pruebas

import models.PeliculaCruda

// Colección de prueba: 19 filas reales copiadas de data/muestra.csv.
// Los espacios de relleno se dejaron tal cual porque limpiarlos es parte de las pruebas.
// Solo están las 13 columnas que usan las reglas.
object DatosPrueba:

  // línea 2 del CSV, id 100
  val lockStock: PeliculaCruda = PeliculaCruda(
    id = "100                                                                                                 ",
    imdbId = "tt0120735",
    title = "Lock, Stock and Two Smoking Barrels                                     ",
    releaseDate = "1998-03-05",
    runtime = "105",
    budget = "1350000",
    revenue = "3897569",
    voteAverage = "7.5",
    voteCount = "1671",
    status = "Released",
    genres = "[{'id': 35, 'name': 'Comedy'}, {'id': 80, 'name': 'Crime'}]                                                                                                         ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 3 del CSV, id 100010
  val flightCommand: PeliculaCruda = PeliculaCruda(
    id = "100010                                                                                              ",
    imdbId = "tt0032477",
    title = "Flight Command                                                          ",
    releaseDate = "1940-12-27",
    runtime = "116",
    budget = "0",
    revenue = "0",
    voteAverage = "6",
    voteCount = "1",
    status = "Released",
    genres = "[{'id': 18, 'name': 'Drama'}, {'id': 10752, 'name': 'War'}]                                                                                                         ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 4 del CSV, id 100017
  val hounded: PeliculaCruda = PeliculaCruda(
    id = "100017                                                                                              ",
    imdbId = "tt0488903",
    title = "Hounded                                                                 ",
    releaseDate = "2006-08-06",
    runtime = "87",
    budget = "0",
    revenue = "0",
    voteAverage = "4.8",
    voteCount = "7",
    status = "Released",
    genres = "[{'id': 18, 'name': 'Drama'}]                                                                                                                                       ",
    spokenLanguages = "[{'iso_639_1': 'de', 'name': 'Deutsch'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 6 del CSV, id 100042
  val dumbAndDumberTo: PeliculaCruda = PeliculaCruda(
    id = "100042                                                                                              ",
    imdbId = "tt2096672",
    title = "Dumb and Dumber To                                                      ",
    releaseDate = "2014-11-12",
    runtime = "110",
    budget = "40000000",
    revenue = "169837010",
    voteAverage = "5.4",
    voteCount = "1140",
    status = "Released",
    genres = "[{'id': 35, 'name': 'Comedy'}]                                                                                                                                      ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "{'id': 96665, 'name': 'Dumb and Dumber Collection', 'poster_path': '/fdB86tl7SKIBWZzm0CbrYjOdE1K.jpg', 'backdrop_path': '/saUnj5K6buVafDfLfTozDH2eqdC.jpg'}    "
  )

  // línea 9 del CSV, id 100089
  val nazisAtTheCenterOfTheEarth: PeliculaCruda = PeliculaCruda(
    id = "100089                                                                                              ",
    imdbId = "tt2130142",
    title = "Nazis at the Center of the Earth                                        ",
    releaseDate = "2012-04-23",
    runtime = "90",
    budget = "0",
    revenue = "0",
    voteAverage = "3.2",
    voteCount = "38",
    status = "Released",
    genres = "[{'id': 12, 'name': 'Adventure'}, {'id': 27, 'name': 'Horror'}, {'id': 28, 'name': 'Action'}, {'id': 53, 'name': 'Thriller'}, {'id': 878, 'name': 'Science Fiction'}",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 20 del CSV, id 100287
  val myAvatarAndMe: PeliculaCruda = PeliculaCruda(
    id = "100287                                                                                              ",
    imdbId = "tt1613763",
    title = "My Avatar and Me                                                        ",
    releaseDate = "2010-11-10",
    runtime = "0",
    budget = "0",
    revenue = "0",
    voteAverage = "0",
    voteCount = "0",
    status = "Released",
    genres = "[{'id': 99, 'name': 'Documentary'}, {'id': 878, 'name': 'Science Fiction'}]                                                                                         ",
    spokenLanguages = "[{'iso_639_1': 'da', 'name': 'Dansk'}]                                                                                                                           ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 34 del CSV, id 101352
  val lAntisemite: PeliculaCruda = PeliculaCruda(
    id = "101352                                                                                              ",
    imdbId = "tt2397489",
    title = "L'Antisémite                                                            ",
    releaseDate = "2012-03-21",
    runtime = "0",
    budget = "90000",
    revenue = "0",
    voteAverage = "0",
    voteCount = "0",
    status = "Released",
    genres = "[{'id': 35, 'name': 'Comedy'}]                                                                                                                                      ",
    spokenLanguages = "[{'iso_639_1': 'fr', 'name': 'Français'}]                                                                                                                        ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 52 del CSV, id 102051
  val unicornCity: PeliculaCruda = PeliculaCruda(
    id = "102051                                                                                              ",
    imdbId = "tt1734589",
    title = "Unicorn City                                                            ",
    releaseDate = "2012-02-24",
    runtime = "103",
    budget = "0",
    revenue = "0",
    voteAverage = "5.5",
    voteCount = "15",
    status = "Released",
    genres = "[{'id': 35, 'name': 'Comedy'}, {'id': 10749, 'name': 'Romance'}]                                                                                                    ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 53 del CSV, id 102051
  val unicornCityRepetida: PeliculaCruda = PeliculaCruda(
    id = "102051                                                                                              ",
    imdbId = "tt1734589",
    title = "Unicorn City                                                            ",
    releaseDate = "2012-02-24",
    runtime = "103",
    budget = "0",
    revenue = "0",
    voteAverage = "5.5",
    voteCount = "15",
    status = "Released",
    genres = "[{'id': 35, 'name': 'Comedy'}, {'id': 10749, 'name': 'Romance'}]                                                                                                    ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 110 del CSV, id 103751
  val taallaPohjantahdenAllaII: PeliculaCruda = PeliculaCruda(
    id = "103751                                                                                              ",
    imdbId = "tt1433826",
    title = "Täällä Pohjantähden alla II                                             ",
    releaseDate = "2010-09-24",
    runtime = "0",
    budget = "0",
    revenue = "0",
    voteAverage = "7.3",
    voteCount = "3",
    status = "        ",
    genres = "[]                                                                                                                                                                  ",
    spokenLanguages = "[]                                                                                                                                                               ",
    belongsToCollection = "{'id': 463068, 'name': 'Täällä Pohjantähden alla (Timo Koivusalo)', 'poster_path': None, 'backdrop_path': None}                                                "
  )

  // línea 152 del CSV, id 105001
  val iceman: PeliculaCruda = PeliculaCruda(
    id = "105001                                                                                              ",
    imdbId = "tt2557256",
    title = "Iceman                                                                  ",
    releaseDate = "2014-04-17",
    runtime = "103",
    budget = "0",
    revenue = "0",
    voteAverage = "4.7",
    voteCount = "61",
    status = "Released",
    genres = "[{'id': 12, 'name': 'Adventure'}, {'id': 36, 'name': 'History'}, {'id': 28, 'name': 'Action'}, {'id': 878, 'name': 'Science Fiction'}, {'id': 35, 'name': 'Comedy'},",
    spokenLanguages = "[{'iso_639_1': 'cn', 'name': '广州话 / 廣州話'}]                                                                                                                       ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 154 del CSV, id 105077
  val battlestarGalacticaThePlan: PeliculaCruda = PeliculaCruda(
    id = "105077                                                                                              ",
    imdbId = "tt1286130",
    title = "Battlestar Galactica: The Plan                                          ",
    releaseDate = "2009-10-27",
    runtime = "112",
    budget = "0",
    revenue = "0",
    voteAverage = "6.6",
    voteCount = "145",
    status = "Released",
    genres = "[{'id': 878, 'name': 'Science Fiction'}, {'id': 28, 'name': 'Action'}, {'id': 12, 'name': 'Adventure'}, {'id': 18, 'name': 'Drama'}]                                ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "{'id': 91697, 'name': 'Battlestar Galactica (Reboot) Collection', 'poster_path': '/yB7QLUglaZSCFtC30emJEqfGuWi.jpg', 'backdrop_path': '/1ynqKxPc4sgDdweAItGt4QL"
  )

  // línea 192 del CSV, id 105833
  val farewellToTheSummerLight: PeliculaCruda = PeliculaCruda(
    id = "105833                                                                                              ",
    imdbId = "tt0063544",
    title = "Farewell to the Summer Light                                            ",
    releaseDate = "1968-12-31",
    runtime = "96",
    budget = "0",
    revenue = "0",
    voteAverage = "8",
    voteCount = "3",
    status = "Released",
    genres = "[{'id': 18, 'name': 'Drama'}, {'id': 10749, 'name': 'Romance'}]                                                                                                     ",
    spokenLanguages = "[{'iso_639_1': 'pt', 'name': 'Português'}, {'iso_639_1': 'en', 'name': 'English'}, {'iso_639_1': 'ja', 'name': '日本語'}, {'iso_639_1': 'es', 'name': 'Español'}, {'",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 200 del CSV, id 105965
  val beverlyHillsChihuahua3: PeliculaCruda = PeliculaCruda(
    id = "105965                                                                                              ",
    imdbId = "tt2224075",
    title = "Beverly Hills Chihuahua 3 - Viva La Fiesta!                             ",
    releaseDate = "2012-09-03",
    runtime = "89",
    budget = "0",
    revenue = "0",
    voteAverage = "5.8",
    voteCount = "33",
    status = "Released",
    genres = "[{'id': 35, 'name': 'Comedy'}, {'id': 10751, 'name': 'Family'}]                                                                                                     ",
    spokenLanguages = "[{'iso_639_1': 'nl', 'name': 'Nederlands'}, {'iso_639_1': 'en', 'name': 'English'}, {'iso_639_1': 'de', 'name': 'Deutsch'}, {'iso_639_1': 'sv', 'name': 'svenska'",
    belongsToCollection = "{'id': 87256, 'name': 'Beverly Hills Chihuahua Collection', 'poster_path': '/v7ofpZSklN0m2ecuHUWeO8S6ZUb.jpg', 'backdrop_path': '/jOIk7nAwq7rKLFz8h25soLVSSFf.j"
  )

  // línea 209 del CSV, id 106136
  val fromAbove: PeliculaCruda = PeliculaCruda(
    id = "106136                                                                                              ",
    imdbId = "tt2065898",
    title = "From Above                                                              ",
    releaseDate = "2014-02-03",
    runtime = "112",
    budget = "0",
    revenue = "0",
    voteAverage = "0.5",
    voteCount = "2",
    status = "Post Pro",
    genres = "[{'id': 10749, 'name': 'Romance'}, {'id': 18, 'name': 'Drama'}]                                                                                                     ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 572 del CSV, id 118013
  val endeavour: PeliculaCruda = PeliculaCruda(
    id = "118013                                                                                              ",
    imdbId = "         ",
    title = "Endeavour                                                               ",
    releaseDate = "",
    runtime = "98",
    budget = "0",
    revenue = "0",
    voteAverage = "6.6",
    voteCount = "19",
    status = "Released",
    genres = "[]                                                                                                                                                                  ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}]                                                                                                                         ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 1176 del CSV, id 138122
  val studentOfTheYear: PeliculaCruda = PeliculaCruda(
    id = "138122                                                                                              ",
    imdbId = "tt2172071",
    title = "Student of the Year                                                     ",
    releaseDate = "2012-10-19",
    runtime = "145",
    budget = "0",
    revenue = "0",
    voteAverage = "6.2",
    voteCount = "49",
    status = "In Produ",
    genres = "[{'id': 35, 'name': 'Comedy'}, {'id': 18, 'name': 'Drama'}, {'id': 10402, 'name': 'Music'}]                                                                         ",
    spokenLanguages = "[{'iso_639_1': 'hi', 'name': 'हिन्दी'}]                                                                                                                          ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 1228 del CSV, id 139909
  val aurinkotuuli: PeliculaCruda = PeliculaCruda(
    id = "139909                                                                                              ",
    imdbId = "tt0140826",
    title = "Aurinkotuuli                                                            ",
    releaseDate = "",
    runtime = "               ",
    budget = "0",
    revenue = "0",
    voteAverage = "0",
    voteCount = "0",
    status = "Released",
    genres = "[]                                                                                                                                                                  ",
    spokenLanguages = "[]                                                                                                                                                               ",
    belongsToCollection = "                                                                                                                                                               "
  )

  // línea 1633 del CSV, id 155
  val theDarkKnight: PeliculaCruda = PeliculaCruda(
    id = "155                                                                                                 ",
    imdbId = "tt0468569",
    title = "The Dark Knight                                                         ",
    releaseDate = "2008-07-16",
    runtime = "152",
    budget = "185000000",
    revenue = "1004558444",
    voteAverage = "8.3",
    voteCount = "12269",
    status = "Released",
    genres = "[{'id': 18, 'name': 'Drama'}, {'id': 28, 'name': 'Action'}, {'id': 80, 'name': 'Crime'}, {'id': 53, 'name': 'Thriller'}]                                            ",
    spokenLanguages = "[{'iso_639_1': 'en', 'name': 'English'}, {'iso_639_1': 'zh', 'name': '普通话'}]                                                                                     ",
    belongsToCollection = "{'id': 263, 'name': 'The Dark Knight Collection', 'poster_path': '/bqS2lMgGkuodIXtDILFWTSWDDpa.jpg', 'backdrop_path': '/xfKot7lqaiW4XpL5TtDlVBA9ei9.jpg'}      "
  )

  // Mismo orden que data/muestra.csv (102051 está dos veces a propósito)
  val coleccion: List[PeliculaCruda] = List(
    lockStock,
    flightCommand,
    hounded,
    dumbAndDumberTo,
    nazisAtTheCenterOfTheEarth,
    myAvatarAndMe,
    lAntisemite,
    unicornCity,
    unicornCityRepetida,
    taallaPohjantahdenAllaII,
    iceman,
    battlestarGalacticaThePlan,
    farewellToTheSummerLight,
    beverlyHillsChihuahua3,
    fromAbove,
    endeavour,
    studentOfTheYear,
    aurinkotuuli,
    theDarkKnight
  )
