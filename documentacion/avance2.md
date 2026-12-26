# Avance 2 — Programa de lectura y limpieza del dataset (PFR-03)

Proyecto integrador · Prácticum 1.1 · Programación Funcional y Reactiva

Dataset: `pi_movies_complete.csv` (472 603 338 bytes, separador `;`, 28 columnas, con encabezado). No se sube al repositorio: se copia en `data/` antes de ejecutar (ver [README](../README.md#4-cómo-ejecutar)).

Entorno verificado: Scala 3.3.7, sbt 1.11.7, kantan.csv 0.8.0 (versión de Scala 2.13), circe-parser 0.14.6, JDK Temurin 21.0.13.

```bash
sbt run                                  # lee, limpia y muestra el resumen del archivo completo (unos 5 s)
sbt "runMain pruebas.PruebasLimpieza"    # 29 comprobaciones del avance 2
```

**Flujo del programa** (arquitectura MVC de consola, la misma del avance 1):

```mermaid
flowchart LR
    CSV["data/pi_movies_complete.csv"] --> L["lectura/LectorCsv<br/>kantan.csv, fila por fila"]
    L -->|"filas de 28 columnas<br/>+ filas rotas"| C["controllers/LimpiezaController"]
    C -->|"cada fila"| P["lectura/ConversorPelicula"]
    P -->|"reglas del avance 1"| U["utils/Validaciones<br/>utils/LimpiezaJson (circe)"]
    P -->|"Either[Descarte, PeliculaLimpia]"| C
    C -->|"duplicados, conteos y motivos"| R["ResultadoLimpieza"]
    R --> V["views/ConsolaView"]
```

1. `LectorCsv` recorre el archivo una sola vez y separa las filas completas (28 columnas) de las rotas.
2. `ConversorPelicula` convierte cada fila completa en una `Pelicula` aplicando las reglas del avance 1: si falla el id o el título, devuelve `Left` con el motivo; si no, `Right` con la película y la lista de lo que se corrigió.
3. `LimpiezaController` quita los duplicados (mismo id), cuenta con `foldLeft` y arma la tabla de motivos.
4. `ConsolaView` muestra el resumen.

---

## 1. Case class

### `Pelicula` — la película ya limpia

Código: [Pelicula.scala#L5-L32](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/models/Pelicula.scala#L5-L32)

`Option` marca los datos que pueden faltar (serán `NULL` en la base de datos). Los nombres de los campos son los de las columnas del CSV en camelCase, igual que en `PeliculaCruda` del avance 1.

| Atributo | Tipo | Columna del CSV | Qué representa | Cómo se limpia |
|---|---|---|---|---|
| `id` | `Int` | `id` | Identificador de la película en TMDB | `validarId`; si falla, la película se descarta (`Left`) |
| `imdbId` | `Option[String]` | `imdb_id` | Código de IMDb (`tt` + 7 u 8 dígitos) | `validarImdbId`; vacío o mal formado → `None` |
| `title` | `String` | `title` | Título | `normalizarTitulo` (`Try`); nulo o vacío → se descarta |
| `originalTitle` | `String` | `original_title` | Título en el idioma original | Se quita el relleno de espacios |
| `originalLanguage` | `Option[String]` | `original_language` | Idioma original (código ISO 639-1) | Relleno; vacío → `None` |
| `overview` | `Option[String]` | `overview` | Sinopsis | Relleno; vacío → `None` |
| `tagline` | `Option[String]` | `tagline` | Frase promocional | Relleno; vacío → `None` |
| `homepage` | `Option[String]` | `homepage` | Sitio web | Relleno; vacío → `None` |
| `posterPath` | `Option[String]` | `poster_path` | Ruta del afiche | Relleno; vacío → `None` |
| `releaseDate` | `Option[LocalDate]` | `release_date` | Fecha de estreno | `validarFecha` (`Either`); vacía o inválida → `None` |
| `runtime` | `Option[Int]` | `runtime` | Duración en minutos | `validarDuracion`; 0 o vacío → `None` |
| `budget` | `Option[Long]` | `budget` | Presupuesto | `limpiarBudget`; el 0 es dato faltante → `None` |
| `revenue` | `Option[Long]` | `revenue` | Ingresos | `limpiarRevenue`; el 0 es dato faltante → `None` |
| `popularity` | `Option[Double]` | `popularity` | Índice de popularidad de TMDB | `toDoubleOption` (acepta la notación científica, por ejemplo `1.27E-4`) |
| `voteAverage` | `Option[Double]` | `vote_average` | Promedio de votos (0 a 10) | `validarCalificacion`; 0 sin votos o fuera de rango → `None` |
| `voteCount` | `Option[Int]` | `vote_count` | Número de votos | `toIntOption` |
| `status` | `Option[String]` | `status` | Estado de la producción | `normalizarEstado`; `Post Pro` → `Post Production`; vacío → `None` |
| `adult` | `Boolean` | `adult` | Contenido para adultos | `"True"` → `true` |
| `video` | `Boolean` | `video` | Es un video | `"True"` → `true` |
| `genres` | `List[Genero]` | `genres` (JSON) | Géneros | `validarGeneros`; lista cortada → `Nil` |
| `spokenLanguages` | `List[Idioma]` | `spoken_languages` (JSON) | Idiomas hablados | `validarIdiomas`; lista cortada → `Nil` |
| `productionCountries` | `List[Pais]` | `production_countries` (JSON) | Países de producción | `validarPaises` (nueva); lista cortada → `Nil` |
| `belongsToCollection` | `Option[Coleccion]` | `belongs_to_collection` (JSON) | Saga a la que pertenece | `validarColeccion`; vacía = sin saga; cortada → `None` |

No están en `Pelicula`: `ratings` (el enunciado pide no procesarla, ver la sección 3), `cast` y `crew` (se dejan para más adelante, como permite el enunciado), `keywords` y `production_companies`.

### Case class anidadas (columnas JSON)

Código: [ElementosJson.scala#L3-L15](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/models/ElementosJson.scala#L3-L15)

| Case class | Atributos | Viene de | Ejemplo real |
|---|---|---|---|
| `Genero` | `id: Int`, `nombre: String` | `genres` | `Genero(35, Comedy)` |
| `Idioma` | `codigoIso: String`, `nombre: String` | `spoken_languages` | `Idioma(en, English)` |
| `Pais` | `codigoIso: String`, `nombre: String` | `production_countries` (nueva en este avance) | `Pais(LA, Lao People's Democratic Republic)` (id 168742) |
| `Coleccion` | `id: Int`, `nombre: String` | `belongs_to_collection` | `Coleccion(304, Ocean's Collection)` (id 161) |

### Case class de apoyo

Código: [ResultadoLimpieza.scala#L5-L55](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/models/ResultadoLimpieza.scala#L5-L55) y [PeliculaCruda.scala#L3-L32](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/models/PeliculaCruda.scala#L3-L32)

| Case class | Atributos | Qué representa |
|---|---|---|
| `PeliculaCruda` | 23 campos `String` | La fila tal como viene, con el relleno de espacios. En este avance se le agregaron 10 columnas (con `""` por defecto, para que la colección de prueba del avance 1 siga igual). |
| `FilaRota` | `numero: Int`, `regla`, `motivo`, `detalle: String` | Una fila que no tiene 28 columnas |
| `LecturaCsv` | `leidas: Int`, `filas: List[PeliculaCruda]`, `rotas: List[FilaRota]` | Lo que devuelve el lector |
| `Correccion` | `regla`, `motivo`, `detalle: String` | Algo que una regla tuvo que arreglar o dejar en `NULL` |
| `PeliculaLimpia` | `pelicula: Pelicula`, `correcciones: List[Correccion]` | Película que pasó la limpieza; sin correcciones = válida tal como venía |
| `Descarte` | `id`, `regla`, `motivo`, `detalle: String` | Lo que va dentro del `Left` cuando una película se descarta |
| `Motivo` | `destino: Destino`, `motivo`, `regla: String`, `registros: Int`, `ejemplo: Option[String]` | Una fila de la tabla de motivos |
| `ResumenEjecucion` | `archivo`, `leidos`, `filasRotas`, `duplicados`, `validos`, `corregidos`, `descartados` | Los totales; `validosFinales` y `cuadra` se calculan |
| `ResultadoLimpieza` | `resumen`, `motivos`, `peliculas`, `rotas`, `descartes` | Lo que el controlador le pasa a la vista |
| `Destino` (`enum`) | `Apartada`, `Duplicada`, `Descartada`, `Corregida` | Agrupa la tabla de motivos |

---

## 2. Librerías

| Librería | Versión | Para qué | Cómo se usó | Línea de `build.sbt` |
|---|---|---|---|---|
| kantan.csv | 0.8.0 (artefacto de Scala 2.13) | Leer el CSV | `asCsvReader[List[String]](rfc.withHeader.withCellSeparator(';'))`: lee fila por fila; cada fila llega como `Either` (`ReadResult`) y se recorre una sola vez con `foldLeft` | `libraryDependencies += ("com.nrinaudo" %% "kantan.csv" % "0.8.0").cross(CrossVersion.for3Use2_13)` |
| circe-parser | 0.14.6 | Leer las columnas JSON y pasarlas a case class | `parse` convierte el texto en `Json` (`Left` si está cortado) y `json.as[List[Genero]]` lo decodifica con `Decoder.forProduct2` | `libraryDependencies += "io.circe" %% "circe-parser" % "0.14.6"` |

Código: [build.sbt#L7-L11](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/build.sbt#L7-L11) · lectura: [LectorCsv.scala#L24-L29](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/LectorCsv.scala#L24-L29) · decodificadores: [LimpiezaJson.scala#L22-L25](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L22-L25)

**kantan.csv con Scala 3.** La [documentación oficial](https://nrinaudo.github.io/kantan.csv/) dice que kantan.csv está disponible solo para Scala 2.12 y 2.13. El proyecto usa Scala 3.3.7, así que se usa la versión de 2.13 con `cross(CrossVersion.for3Use2_13)`. Antes de programar se probó en un proyecto aparte: compila, y lee el archivo completo en 2,6 segundos.

**Por qué `List[String]` y no `readCsv[List, Pelicula]`.**
- `kantan.csv-generic`, que deriva solo el decodificador de una case class, usa shapeless de Scala 2 y no funciona en Scala 3. A mano, `RowDecoder.decoder` llega hasta 22 columnas, y `Pelicula` tiene 23 campos.
- Leer cada fila como `List[String]` permite contar las columnas y apartar las filas rotas antes de convertir.
- Se usa `asCsvReader`, como sugiere el enunciado: así nunca se tiene el archivo entero en memoria, y `ratings` (hasta 4 MB por celda) se suelta apenas se lee la fila.

**Codificación.** El lector fija UTF-8 con `given Codec = Codec.UTF8` ([LectorCsv.scala#L27-L29](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/LectorCsv.scala#L27-L29)). Sin esto, kantan usa la codificación del sistema, y con Java 17 en Windows las tildes de títulos como *L'Antisémite* se leían dañadas.

---

## 3. Lectura del CSV

Código: [LectorCsv.scala#L35-L81](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/LectorCsv.scala#L35-L81)

- **Separador:** `;`, configurado con `withCellSeparator(';')`. La primera fila es el encabezado (`withHeader`) y las columnas se toman en el orden del dataset ([LectorCsv.scala#L14-L20](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/LectorCsv.scala#L14-L20), el mismo de BD-02).
- **Cómo se detectan las filas rotas:** kantan entrega cada fila como una lista de celdas. `esFilaCompleta` revisa que tenga 28 columnas. Si no las tiene, la fila se aparta como `FilaRota` con su número, el motivo y un detalle (cuántas columnas trajo y, si es el comienzo de una película, su id). Todo pasa dentro de un solo `foldLeft` sobre el archivo.
- **Qué se hace con ellas:** se apartan y se cuentan. No se intenta unir los pedazos: el enunciado pide detectarlas y apartarlas sin que el programa se detenga. Salen en el resumen y en el detalle de la consola.
- **Errores del archivo (`Either` y `Try`):** si el archivo no existe, si la ruta es una carpeta o si la lectura falla (archivo bloqueado o que se corta a mitad), `leerArchivo` devuelve `Left` con el mensaje. `Main` lo muestra sin caerse. Cuando kantan no puede leer, no lanza una excepción: devuelve un `Left` en la lista de filas. Por eso ese `Left` se trata como error del archivo y no como una fila más; así nunca se muestra un resumen con filas que faltan.

**Las 17 filas rotas del archivo completo** (copiadas de la salida del programa; "fila N" es el número de registro sin contar el encabezado):

| Película (id) | Filas | Pedazos |
|---|---|---|
| 108869 | 302, 303 | 10 + 19 columnas |
| 109516 | 333, 334 | 10 + 19 |
| 117680 | 562, 563 | 10 + 19 |
| 124504 | 709, 710, 711 | 10 + 1 + 19 |
| 131880 | 971, 972 | 10 + 19 |
| 137002 | 1129, 1130, 1131, 1132 | 10 + 1 + 1 + 19 |
| 166007 | 1978, 1979 | 10 + 19 |

Las 17 filas rotas son **7 películas** partidas por saltos de línea sin comillas dentro de `overview`. El primer pedazo (10 columnas) trae el id; el último (19 columnas) trae el resto de la fila. Ninguna de estas 7 películas aparece completa en otra fila, así que no llegan a la salida. Por eso el archivo tiene 3 487 películas, aunque kantan entrega 3 497 filas (3 480 completas + 17 pedazos).

> "fila N" cuenta registros, no líneas del archivo. Dos registros (ids 110671 y 2805) tienen un salto de línea dentro de comillas, que es válido, así que a partir de ellos la línea física es un poco mayor (por ejemplo, la fila 302 está en la línea 303 y la 562 en la 564).

### Revisión de `ratings` (no se procesa en este avance)

Como pide el enunciado, `ratings` no está en `Pelicula` ni se procesa: kantan la lee como texto al recorrer la fila y se descarta en ese momento ([LectorCsv.scala#L91-L120](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/LectorCsv.scala#L91-L120)). Lo que se vio al revisarla con un script de Python aparte (no forma parte del programa):

- Es la única columna en JSON estándar (comillas dobles): una lista de objetos `{"userId", "rating", "timestamp"}`.
- En las 3 402 películas únicas hay 5 151 634 calificaciones de 253 427 usuarios. Ningún usuario califica dos veces la misma película.
- `rating` va de 0,5 a 5 en pasos de 0,5 (otra escala que `vote_average`, que va de 0 a 10). `timestamp` está en segundos Unix (de 1995 a 2017).
- 489 películas traen un solo objeto en lugar de una lista, y una película llega a tener 77 045 calificaciones (más de 4 MB en una celda).
- **Cómo se podría resumir más adelante:** decodificarla con circe a `List[Calificacion]` (envolviendo en una lista el objeto suelto) y sacar con un `foldLeft` la cantidad de calificaciones y el promedio por película.

---

## 4. Lectura de las columnas JSON

Código: [LimpiezaJson.scala#L13-L81](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L13-L81) · uso en la conversión: [ConversorPelicula.scala#L63-L125](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/ConversorPelicula.scala#L63-L125)

| Columna | Case class de destino | Regla (función) | Cortadas en el archivo* | Qué se hace si viene cortada |
|---|---|---|---|---|
| `genres` | `List[Genero]` | `validarGeneros` | 29 | Lista vacía y se anota la corrección |
| `spoken_languages` | `List[Idioma]` | `validarIdiomas` | 42 | Lista vacía y se anota la corrección |
| `production_countries` | `List[Pais]` | `validarPaises` (nueva) | 34 | Lista vacía y se anota la corrección |
| `belongs_to_collection` | `Option[Coleccion]` | `validarColeccion` | 73 | `None` y se anota la corrección (vacía = la película no tiene saga, no es corrección) |

\* Sobre las 3 402 películas únicas.

Las reglas JSON son las del avance 1 y siguen en `utils/LimpiezaJson.scala`; `validarPaises` se agregó en este avance con la misma función `decodificarLista`. La lectura de estas columnas al armar la `Pelicula` está en `lectura/ConversorPelicula.scala`. No se movieron a `lectura/` para no duplicar las reglas que ya se evaluaron en el avance 1.

**Comillas simples.** El dataset trae literales de Python (`'name': 'Comedy'`, `None`, `\xa0`), no JSON. Cambiar todas las `'` por `"` rompería los textos con apóstrofo. Por eso `convertirLiteralPython` ([LimpiezaJson.scala#L27-L49](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L27-L49)) busca cada cadena completa con una expresión regular y la convierte de a una: `'...'` → `"..."`, `\'` → `'`, `"` → `\"`, `\xHH` → `\u00HH`, y `None`/`True`/`False` → `null`/`true`/`false`. Casos reales que lo prueban:

- `belongs_to_collection` de *Ocean's Eleven* (id 161): `{'id': 304, 'name': "Ocean's Collection", ...}` → `Coleccion(304, Ocean's Collection)`
- `production_countries` de *The Rocket* (id 168742): `... 'name': "Lao People's Democratic Republic" ...` → `Pais(LA, Lao People's Democratic Republic)`

**Arreglo en este avance.** La expresión regular del avance 1 repetía la alternativa carácter por carácter. Con un texto de unos 2 000 caracteres dentro de una columna JSON, Java se quedaba sin pila (`StackOverflowError`), y ese error no lo atrapan ni `Try` ni `Either`. En el dataset no pasa (el texto más largo entre comillas en estas columnas tiene 56 caracteres), pero contradice que ningún dato detenga el programa. Se cambió a la forma "desenrollada" ([LimpiezaJson.scala#L13-L17](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L13-L17)), que da los mismos resultados con los datos reales, y se agregó una prueba con un nombre de 100 000 caracteres.

**JSON cortados (`Either`).** `parse` de circe devuelve `Left` cuando el texto está cortado, y `json.as[...]` devuelve `Left` si la estructura no es la esperada. En `ConversorPelicula`, `conLista` y `conEither` reciben ese `Either`:

- con `Right` usan el valor;
- con `Left` dejan la lista vacía (o `None`) y guardan una `Correccion` con el mensaje de la regla.

La película no se descarta por esto. Las cuatro columnas tienen ancho fijo (`genres` 164 caracteres, `spoken_languages` 161, `production_countries` 187 y `belongs_to_collection` 159), y todos los valores que fallan llegan justo a ese ancho: están cortados. Los elementos anteriores al corte están completos y se podrían recuperar en un avance posterior; aquí quedan vacíos, como se definió en BD-03.

---

## 5. Resumen de ejecución

Resultado de `sbt run` con el archivo completo:

| Archivo | Leídos | Filas rotas | Duplicados | Corregidos | Descartados | Válidos finales |
|---|---:|---:|---:|---:|---:|---:|
| pi_movies_complete.csv | 3 497 | 17 | 78 | 2 858 | 0 | 3 402 |

**Comprobación:** 3 497 leídos = 3 402 válidos finales + 0 descartados + 17 filas rotas + 78 duplicados. El programa lo verifica con `ResumenEjecucion.cuadra` ([ResultadoLimpieza.scala#L31-L45](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/models/ResultadoLimpieza.scala#L31-L45)).

Cómo se leen las cifras:

- **Leídos (3 497):** filas que entrega kantan sin contar el encabezado. Son 3 480 completas y 17 pedazos (7 películas).
- **Filas rotas (17):** filas con un número de columnas distinto de 28 (sección 3).
- **Duplicados (78):** copias de 62 ids. Se queda la primera aparición. En 61 de esos ids las copias son idénticas; el id 159849 aparece 12 veces y 6 de sus copias solo cambian en `crew`.
- **Descartados (0):** solo se descarta una película si su id no es válido o si no tiene título. Ninguna de las 3 480 filas completas está en ese caso. El mecanismo (`Left` con el motivo) está probado en `PruebasLimpieza` con datos construidos: un id `"1963-07-31"` y un título solo con espacios.
- **Corregidos (2 858):** películas que se quedan, pero en las que al menos una regla cambió o dejó en `NULL` un valor. Quitar el relleno de espacios no cuenta como corrección (lo necesitan todas las filas).
- **Válidos finales (3 402):** 544 películas sin ninguna corrección + 2 858 corregidas.

Para hacer las cuentas, el controlador primero convierte cada fila (`Left` = descartada) y después busca duplicados sobre el id ya validado, con la regla `marcarDuplicados` del avance 1 ([LimpiezaController.scala#L24-L52](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/controllers/LimpiezaController.scala#L24-L52)). Así `"0161"` y `"161"` cuentan como el mismo id, y si la primera copia de una película estuviera rota no se perdería la buena (los dos casos tienen prueba).

> **Diferencias con `avance1.md`.** El avance 1 contó los problemas sobre las 3 480 filas completas, con duplicados. El avance 2 los cuenta sobre las 3 402 películas únicas. Por eso, por ejemplo, `runtime` pasa de 113 (104 ceros y 9 vacíos) a 111 (102 ceros y 9 vacíos), y `spoken_languages` cortadas de 43 a 42.

**Captura de la ejecución** (salida real de `sbt run`):

![Resumen de ejecución con pi_movies_complete.csv](img/avance2_resumen_ejecucion.png)

Las cifras se comprobaron aparte con un script de Python que lee el CSV fila por fila y aplica las mismas reglas, y coinciden una por una: el resumen, los 12 motivos de corrección y los ejemplos.

---

## 6. Motivos de descarte o corrección

Código: catálogo de motivos [ConversorPelicula.scala#L12-L45](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/ConversorPelicula.scala#L12-L45) · conteo [LimpiezaController.scala#L54-L83](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/controllers/LimpiezaController.scala#L54-L83)

| Resultado | Motivo | Registros | Regla (función) aplicada | Ejemplo |
|---|---|---:|---|---|
| Fila rota | Fila con un número de columnas distinto de 28 | 17 | [`LectorCsv.esFilaCompleta`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/LectorCsv.scala#L35-L36) | fila 302 |
| Duplicado | id repetido: se queda la primera aparición | 78 | [`marcarDuplicados`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L93-L106) | id 102051 |
| Descartado | id vacío, no numérico o no positivo | 0 | [`validarId`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L23-L31) | — |
| Descartado | Título nulo o vacío | 0 | [`normalizarTitulo`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L33-L38) | — |
| Corregido | `budget` en 0 o no numérico → NULL | 2 560 | [`limpiarBudget`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L40-L48) | id 100010 |
| Corregido | `revenue` en 0 o no numérico → NULL | 2 609 | [`limpiarRevenue`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L40-L48) | id 100010 |
| Corregido | `release_date` vacía o inválida → NULL | 6 | [`validarFecha`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L50-L54) | id 118013 |
| Corregido | `runtime` vacío o en 0 → NULL | 111 | [`validarDuracion`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L56-L59) | id 100287 |
| Corregido | `vote_average` sin votos o fuera de rango → NULL | 233 | [`validarCalificacion`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L61-L76) | id 100287 |
| Corregido | `status` cortado → se completa | 6 | [`normalizarEstado`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L78-L87) | id 106136 (`Post Pro` → `Post Production`) |
| Corregido | `status` vacío o desconocido → NULL | 5 | [`normalizarEstado`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L78-L87) | id 103751 |
| Corregido | `imdb_id` vacío o sin formato → NULL | 1 | [`validarImdbId`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L89-L91) | id 118013 |
| Corregido | `genres` cortado o mal formado → lista vacía | 29 | [`validarGeneros`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L55-L57) | id 100089 |
| Corregido | `spoken_languages` cortado o mal formado → lista vacía | 42 | [`validarIdiomas`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L59-L60) | id 105833 |
| Corregido | `production_countries` cortado o mal formado → lista vacía | 34 | [`validarPaises`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L62-L64) | id 101006 |
| Corregido | `belongs_to_collection` cortado → sin colección | 73 | [`validarColeccion`](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/LimpiezaJson.scala#L66-L73) | id 105077 |

Una película puede tener varias correcciones, así que la suma de la tabla (5 709 correcciones) es mayor que las 2 858 películas corregidas. De ellas, 424 tienen 1 corrección, 2 071 tienen 2 (casi siempre `budget` y `revenue` en 0), 314 tienen 3, 44 tienen 4 y 5 tienen 5. Cada corrección guarda además el mensaje exacto de la regla (por ejemplo `valor original '0'`, `fecha vacía` o `'Post Pro' -> 'Post Production'`), que la consola muestra en los ejemplos.

Detrás de cada motivo: en `budget` y `revenue` el valor siempre es `0`; en `runtime` hay 102 ceros y 9 vacíos; los 233 de `vote_average` tienen 0 votos; las 6 fechas y el `imdb_id` están vacíos; en `status` hay 5 vacíos, 5 `Post Pro` y 1 `In Produ`.

---

## 7. Funciones de orden superior y map / filter / flatMap / collect / foldLeft

No hay ningún `for`, `while` ni `var` en `src/` (se revisó con `grep`).

| Función | Dónde | Función que recibe | Para qué |
|---|---|---|---|
| `foldLeft` | [LectorCsv.scala#L52-L64](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/LectorCsv.scala#L52-L64) | Anónima con `case` sobre `Right`/`Left` | Recorrer el CSV una sola vez separando filas completas y rotas |
| `foldLeft` | [Validaciones.scala#L98-L106](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/utils/Validaciones.scala#L98-L106) | Anónima que llama a `validarDuplicado` | Marcar los ids repetidos (regla del avance 1, sin cambios) |
| `foldLeft` | [LimpiezaController.scala#L37-L40](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/controllers/LimpiezaController.scala#L37-L40) | Anónima | Contar en una pasada las películas sin cambios y las corregidas |
| `foldLeft` | [LimpiezaController.scala#L71-L75](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/controllers/LimpiezaController.scala#L71-L75) | Anónima | Sumar cuántos registros tiene cada motivo y guardar el primer ejemplo |
| `map` | [LimpiezaController.scala#L26-L29](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/controllers/LimpiezaController.scala#L26-L29) | Nombrada como valor: `ConversorPelicula.convertir` | Convertir cada fila en `Either[Descarte, PeliculaLimpia]` |
| `collect` | [LimpiezaController.scala#L26-L35](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/controllers/LimpiezaController.scala#L26-L35) | Funciones parciales `case Left(...)` / `case Right(...)` | Separar descartadas y limpias, y únicas y duplicadas |
| `flatMap` | [ConversorPelicula.scala#L108-L110](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/ConversorPelicula.scala#L108-L110) | Anónima `_.correccion` | Quedarse solo con las columnas que sí se corrigieron (descarta los `None`) |
| `flatMap` | [LimpiezaController.scala#L61-L69](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/controllers/LimpiezaController.scala#L61-L69) | Anónima | Juntar las correcciones de todas las películas |
| `flatMap` (sobre `Either`) | [ConversorPelicula.scala#L50-L61](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/ConversorPelicula.scala#L50-L61) | Anónima `id => ...` | Encadenar `validarId` (`Either`) y `normalizarTitulo` (`Try`): si el primero falla, el segundo no se evalúa |
| `filter` | [ConsolaView.scala#L54-L68](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/views/ConsolaView.scala#L54-L68) y [ConversorPelicula.scala#L135-L137](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/ConversorPelicula.scala#L135-L137) | Anónimas | Elegir los motivos de cada sección; dejar en `None` los textos vacíos |
| Funciones como parámetro | [ConversorPelicula.scala#L63-L125](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/lectura/ConversorPelicula.scala#L63-L125) | Nombradas: `Validaciones.limpiarBudget`, `LimpiezaJson.validarGeneros`…; anónima: `promedio => Validaciones.validarCalificacion(promedio, cruda.voteCount)` | `conOption`, `conEither` y `conLista` reciben la regla como función y la aplican igual a todas las columnas |

Se reutilizan **14 reglas**: las 13 del avance 1 sin cambios (salvo el arreglo de la expresión regular de la sección 4) más `validarPaises`. Se aplican a todas las filas del archivo.

---

## 8. Pruebas

Comando: `sbt "runMain pruebas.PruebasLimpieza"` · Código: [PruebasLimpieza.scala](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/pruebas/PruebasLimpieza.scala)

Resultado: **29 comprobaciones: 29 correctas, 0 fallidas.** Las pruebas del avance 1 siguen pasando: `sbt "runMain pruebas.PruebasReglas"`, 57 de 57.

| Grupo | Qué se prueba |
|---|---|
| Lectura ([L84-L122](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/pruebas/PruebasLimpieza.scala#L84-L122)) | `data/muestra.csv` da 19 filas y ninguna rota. Un CSV construido con 3 pedazos los aparta con su detalle (el primero con el id). Una ruta que no existe, una carpeta y una lectura que se corta a mitad devuelven `Left`. |
| Conversión ([L126-L201](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/pruebas/PruebasLimpieza.scala#L126-L201)) | *Ocean's Eleven* con su `Coleccion(304, Ocean's Collection)` y sin correcciones. Países con apóstrofo (id 168742). Un nombre de 100 000 caracteres. Las correcciones reales de los ids 100287, 106136 y 100089. Los dos `Left` de descarte (id inválido y título vacío). |
| Resumen ([L205-L286](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/a0cca05622e196ea8e551319fedbb87dae129345/src/main/scala/pruebas/PruebasLimpieza.scala#L205-L286)) | Las cifras de `muestra.csv` (19 leídos, 1 duplicado, 3 sin cambios, 15 corregidos). `cuadra` da `true` en un resumen real y `false` en uno construido que no cuadra. Duplicados con `"161"` y `"0161"`. Primera copia sin título y segunda bien. La tabla de motivos tiene exactamente las 16 filas del catálogo. |

El reporte del avance 1 (las 13 reglas sobre la colección de prueba) ahora se corre con `sbt "runMain pruebas.ReporteColeccion"`, porque `Main` pasó a limpiar el dataset completo.
