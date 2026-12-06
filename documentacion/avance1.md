# Avance 1 — Reglas y funciones de limpieza y validación (PFR-01 y PFR-02)

Proyecto integrador · Prácticum 1.1 · Programación Funcional y Reactiva

Dataset: `pi_movies_complete.csv`, que no se sube al repositorio (separador `;`, 28 columnas, 3 497 registros lógicos; pesa unos 472 MB porque la columna `ratings` llega a 4 MB por fila).
Muestra usada: [`data/muestra.csv`](../data/muestra.csv) (encabezado + las 19 filas de la colección de prueba, copiadas sin modificar).

Entorno de ejecución verificado: Scala 3.3.7, sbt 1.11.7, Circe Parser 0.14.6, JDK Temurin 21.0.13.

---

## 1. Problemas de calidad del dataset

Se revisaron las primeras 200 filas lógicas (líneas físicas 2 a 201) con un lector CSV que respeta `;`, comillas y codificación UTF-8, sin abrir el archivo en Excel. Para confirmar si cada problema era aislado, también se contó en el archivo completo.

| # | Columna | Problema | Ejemplo real (id) | Frecuencia | Tratamiento propuesto |
|---|---|---|---|---|---|
| 1 | `id`, `title` y demás columnas de texto | Relleno de espacios al final (columnas de ancho fijo: `id` 100 caracteres, `title` 72, `status` 8, `runtime` 15) | 100: `"100"` + 97 espacios; título `"Lock, Stock and Two Smoking Barrels"` + 37 espacios | 200 de 200 | Quitar el relleno (`trim`) antes de convertir |
| 2 | `id` | Filas repetidas: el mismo `id` aparece dos veces con la fila idéntica | 102051 (líneas 52 y 53), 103851, 104041 | 3 ids en las 200 primeras; 62 ids en el archivo (61 con la fila completa idéntica) | Conservar la primera aparición y descartar las siguientes |
| 3 | `budget` | 0 representa dato faltante, no un presupuesto real | 100287 | 177 de 200 | `None` → NULL |
| 4 | `revenue` | 0 representa dato faltante | 101352 (tiene `budget` 90000 pero `revenue` 0) | 174 de 200 | `None` → NULL |
| 5 | `release_date` | Fecha vacía | 118013, 139909 | 0 de 200; 6 en el archivo | `Left("fecha vacía")` → NULL |
| 6 | `runtime` | 0 o celda solo con espacios = duración desconocida | 100287 (`0`), 139909 (15 espacios) | 10 ceros en 200; 104 ceros y 9 vacíos en el archivo | `None` → NULL |
| 7 | `vote_average` | 0 con `vote_count` = 0: no es una nota, es ausencia de votos | 100287 | 18 de 200 | `Left("sin votos")` → NULL |
| 8 | `status` | Valores cortados a 8 caracteres y celdas vacías | 106136 (`Post Pro`), 138122 (`In Produ`), 103751 (vacío) | 1 vacío en 200; en el archivo: 5 vacíos, 5 `Post Pro`, 1 `In Produ` | Corregir si es prefijo de un único estado de TMDB; vacío → NULL |
| 9 | `imdb_id` | Código vacío | 118013 | 0 de 200; 1 en el archivo | `None` → NULL |
| 10 | Columnas JSON (`genres`, `spoken_languages`, `belongs_to_collection`, `cast`…) | No es JSON estándar sino literal de Python: comillas simples, `None`, y comillas dobles cuando el texto lleva apóstrofo | `cast` de 100: `"'Hatchet' Harry Lonsdale"` | Todas las filas | Convertir token por token (no reemplazar comillas de forma global) |
| 11 | `keywords`, `spoken_languages` | Escapes de Python `\xa0`, `\x9a` que no existen en JSON | 107246 (`'waiterss\xa0'`), 144570 | 17 filas en el archivo | Convertir `\xHH` en `\u00HH` |
| 12 | `genres` | Lista JSON cortada a mitad de un elemento | 100089, 105001 | 2 de 200; 29 en el archivo | `Left(motivo)` → sin géneros para esa película (no se descarta la película) |
| 13 | `spoken_languages` | Lista JSON cortada | 105833, 105965 | 2 de 200; 43 en el archivo | `Left(motivo)` → sin idiomas para esa película |
| 14 | `belongs_to_collection` | Vacía cuando no hay saga (válido) y a veces cortada | Vacía: 100; cortada: 105077, 105965 | 187 vacías y 2 cortadas en 200; 73 cortadas en el archivo | Vacía → `Right(None)`; cortada → `Left(motivo)` |
| 15 | `cast`, `crew`, `production_countries`, `production_companies`, `keywords` | Listas JSON cortadas | `cast` 100042; `production_countries` 101006 | `cast` 2 de 200 | Se tratarán en PFR-03 con la misma conversión de `LimpiezaJson` |
| 16 | `overview` (fila completa) | Saltos de línea sin comillas dentro de `overview`: el registro queda partido en varias líneas físicas y, si se lee por líneas, en la posición de `id` queda otro dato | 108869 (líneas 303–304: en la posición de `id` queda `1963-07-31`) | 7 registros (17 líneas físicas) en el archivo | Se resolverá en el lector del dataset completo (PFR-03) |
| 17 | `popularity` | Notación científica (`1e-06`) | 100185 | 17 filas en el archivo | No es un error: `toDouble` la interpreta; se documenta |

---

## 2. Reglas de limpieza y validación

Todas las reglas son funciones puras: reciben el texto crudo y devuelven `Option`, `Either` o `Try`; no imprimen, no leen archivos y no modifican variables externas. Se implementaron **13 reglas sobre problemas distintos** (más la función auxiliar `convertirLiteralPython`): 8 con `Either`, 4 con `Option` y 1 con `Try`; **3 trabajan sobre columnas JSON**.

Criterio de conteo usado en todo el avance: un registro es **válido** para una regla si, después de limpiar, el dato se puede usar (aunque se haya corregido); es **inválido** si el dato no se puede usar y se almacenará como NULL o se descartará.

### Regla 1 — `validarId`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `id` | Quitar el relleno; debe ser entero positivo | Relleno de espacios, texto no numérico, vacío | **Either**: el id es la clave primaria; hay varios motivos de rechazo y conviene saber cuál fue | Descartar el registro si es inválido |

Código: [Validaciones.scala#L23-L31](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L23-L31)

```scala
// El id viene con espacios hasta completar 100 caracteres.
// Either porque es la clave primaria y si falla queremos saber por qué.
def validarId(texto: String): Either[String, Int] =
  val limpio = recortar(texto)
  if limpio.isEmpty then Left("id vacío")
  else
    limpio.toIntOption
      .toRight(s"id no numérico: '$limpio'")
      .filterOrElse(_ > 0, s"id no positivo: '$limpio'")
```

Cómo funciona: `recortar` quita el relleno; `toIntOption` da `None` si no es número y `toRight` lo pasa a `Left` con el motivo; `filterOrElse` rechaza el 0 y los negativos.

### Regla 2 — `normalizarTitulo`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `title` | Quitar el relleno; no puede ser nulo ni vacío | Relleno de 72 caracteres, texto nulo | **Try**: `trim` sobre un texto nulo lanza `NullPointerException`; `Try` la captura como `Failure` (también se usa `Failure` para el título vacío) | Corregir (trim); si falla, descartar |

Código: [Validaciones.scala#L33-L38](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L33-L38)

```scala
// Try porque hacer trim sobre null lanza una excepción
def normalizarTitulo(texto: String): Try[String] =
  Try(Objects.requireNonNull(texto, "título nulo").trim).flatMap { titulo =>
    if titulo.nonEmpty then Success(titulo)
    else Failure(IllegalArgumentException("título vacío"))
  }
```

Cómo funciona: `requireNonNull` lanza la excepción con el mensaje "título nulo" y `Try` la guarda como `Failure`. Con `flatMap` se rechaza también el título vacío.

### Regla 3 — `limpiarBudget`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `budget` | Solo un entero mayor que 0 es un monto | 0 como dato faltante, texto no numérico | **Option**: el único caso es "no hay monto"; `None` expresa la ausencia sin inventar un valor | NULL |

Código: [Validaciones.scala#L40-L48](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L40-L48)

```scala
// En budget y revenue el 0 es dato faltante, no un monto real -> None (NULL)
def limpiarBudget(texto: String): Option[Long] =
  limpiarMontoPositivo(texto)

def limpiarRevenue(texto: String): Option[Long] =
  limpiarMontoPositivo(texto)

private def limpiarMontoPositivo(texto: String): Option[Long] =
  recortar(texto).toLongOption.filter(_ > 0)
```

Cómo funciona: `toLongOption` da `None` si el texto no es número y `filter(_ > 0)` vuelve `None` el 0. `limpiarRevenue` usa la misma función privada.

### Regla 4 — `limpiarRevenue`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `revenue` | Solo un entero mayor que 0 es un monto | 0 como dato faltante | **Option**: igual que `budget`; comparten la función privada `limpiarMontoPositivo` para no duplicar lógica | NULL |

Código: [Validaciones.scala#L40-L48](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L40-L48)

Usa el mismo código de la regla 3: `limpiarRevenue` llama a `limpiarMontoPositivo`, igual que `limpiarBudget`.

### Regla 5 — `validarFecha`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `release_date` | Fecha ISO `aaaa-mm-dd` existente | Vacía, formato incorrecto | **Either**: distingue "fecha vacía" de "fecha inválida" y conserva el texto original en el mensaje | NULL |

Código: [Validaciones.scala#L50-L54](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L50-L54)

```scala
// Either para diferenciar fecha vacía de formato incorrecto
def validarFecha(texto: String): Either[String, LocalDate] =
  val limpio = recortar(texto)
  if limpio.isEmpty then Left("fecha vacía")
  else Try(LocalDate.parse(limpio)).toEither.left.map(_ => s"fecha inválida: '$limpio'")
```

Cómo funciona: `LocalDate.parse` lanza una excepción si la fecha no está en formato `aaaa-mm-dd`; `Try(...).toEither` la pasa a `Left` y `left.map` la cambia por un mensaje corto.

### Regla 6 — `validarDuracion`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `runtime` | Entero mayor que 0 (sin máximo: hay miniseries reales de 877 min, id 150004) | 0 o celda vacía | **Option**: ambos casos significan lo mismo, "duración desconocida" | NULL |

Código: [Validaciones.scala#L56-L59](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L56-L59)

```scala
// runtime en 0 o vacío = no se sabe la duración.
// No ponemos máximo porque hay miniseries reales de 877 minutos (id 150004).
def validarDuracion(texto: String): Option[Int] =
  recortar(texto).toIntOption.filter(_ > 0)
```

Cómo funciona: `toIntOption` da `None` en la celda vacía y `filter(_ > 0)` en el 0, así los dos casos terminan en `None`.

### Regla 7 — `validarCalificacion`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `vote_average` (con `vote_count`) | Debe haber votos y la nota debe estar en [0, 10]; se conservan los decimales (`Double`) | 0 sin votos, no numérico, fuera de rango | **Either**: hay tres motivos distintos de rechazo | NULL |

Código: [Validaciones.scala#L61-L76](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L61-L76)

```scala
// Un 0 con 0 votos no es una nota real. Se devuelve Double para no perder decimales.
def validarCalificacion(promedio: String, votos: String): Either[String, Double] =
  val promedioLimpio = recortar(promedio)
  val votosLimpios = recortar(votos)
  promedioLimpio.toDoubleOption
    .toRight(s"vote_average no numérico: '$promedioLimpio'")
    .flatMap { nota =>
      votosLimpios.toIntOption
        .toRight(s"vote_count no numérico: '$votosLimpios'")
        .filterOrElse(_ > 0, "sin votos: el 0 no es una calificación real")
        .map(_ => nota)
    }
    .filterOrElse(
      nota => nota >= calificacionMinima && nota <= calificacionMaxima,
      s"vote_average fuera de rango [0, 10]: '$promedioLimpio'"
    )
```

Cómo funciona: primero se convierte la nota, después con `flatMap` se revisan los votos (si son 0 sale `Left`) y al final `filterOrElse` controla el rango [0, 10]. El primer error que aparece es el que queda en el `Left`.

### Regla 8 — `normalizarEstado`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `status` | Debe ser un estado de TMDB; si es el inicio de **un único** estado conocido se completa | Valor cortado, vacío, desconocido o ambiguo | **Either**: distingue vacío, desconocido y ambiguo; `Right` devuelve el valor corregido | Corregir (`Post Pro` → `Post Production`); vacío → NULL |

Código: [Validaciones.scala#L78-L87](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L78-L87)

```scala
// status viene cortado a 8 letras ("Post Pro", "In Produ").
// Solo se completa si coincide con un único estado conocido.
def normalizarEstado(texto: String): Either[String, String] =
  val limpio = recortar(texto)
  if limpio.isEmpty then Left("estado vacío")
  else
    estadosConocidos.filter(estado => estado.startsWith(limpio)) match
      case List(estado) => Right(estado)
      case Nil          => Left(s"estado desconocido: '$limpio'")
      case candidatos   => Left(s"estado ambiguo: '$limpio' (${candidatos.mkString(", ")})")
```

Cómo funciona: `filter` busca los estados que empiezan con el texto y el `match` decide según cuántos encontró: uno se corrige, ninguno es desconocido y varios es ambiguo.

### Regla 9 — `validarImdbId`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `imdb_id` | `tt` seguido de 7 u 8 dígitos | Vacío o con otro formato | **Option**: la película sigue identificada por su `id` de TMDB; solo interesa si el código existe | NULL |

Código: [Validaciones.scala#L89-L91](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L89-L91)

```scala
// imdb_id vacío -> None; la película igual se identifica con su id de TMDB
def validarImdbId(texto: String): Option[String] =
  Option(recortar(texto)).filter(patronImdbId.matches)
```

Cómo funciona: `filter` con `patronImdbId.matches` deja el código solo si cumple el formato; si no, queda `None`.

### Regla 10 — `validarGeneros` (JSON)

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `genres` | Debe ser un arreglo de objetos con `id` entero y `name`; `[]` es válido | Literal de Python, lista cortada | **Either**: conserva el motivo (JSON cortado o estructura incorrecta) y diferencia `[]` (`Right(Nil)`) de un error | Película sin géneros asociados; no se descarta la película |

Código: [LimpiezaJson.scala#L52-L54](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/LimpiezaJson.scala#L52-L54) y [decodificarLista#L68-L74](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/LimpiezaJson.scala#L68-L74)

```scala
// "[]" es válido; una lista cortada (ej. id 100089) da Left
def validarGeneros(texto: String): Either[String, List[Genero]] =
  decodificarLista[Genero](texto, "genres")
```

```scala
private def decodificarLista[A: Decoder](texto: String, columna: String): Either[String, List[A]] =
  val limpio = Option(texto).map(_.trim).getOrElse("")
  if limpio.isEmpty then Left(s"$columna vacío")
  else
    analizarJson(limpio).flatMap { json =>
      json.as[List[A]].left.map(_ => s"$columna no es un arreglo con la estructura esperada")
    }
```

Cómo funciona: `decodificarLista` es genérica (`[A: Decoder]`) y la usan géneros e idiomas: `analizarJson` convierte el literal de Python a JSON y Circe lo lee como `List[A]`. Si el JSON está cortado falla el primer paso; si no tiene la estructura esperada, falla el segundo.

### Regla 11 — `validarIdiomas` (JSON)

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `spoken_languages` | Arreglo de objetos con `iso_639_1` y `name` | Literal de Python, lista cortada, escapes `\x` | **Either**: mismo criterio que `genres` | Película sin idiomas asociados |

Código: [LimpiezaJson.scala#L56-L57](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/LimpiezaJson.scala#L56-L57)

```scala
def validarIdiomas(texto: String): Either[String, List[Idioma]] =
  decodificarLista[Idioma](texto, "spoken_languages")
```

Cómo funciona: igual que `validarGeneros`, pero con el decodificador de `Idioma` (`iso_639_1` y `name`).

### Regla 12 — `validarColeccion` (JSON)

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `belongs_to_collection` | Vacía = sin saga (válido); si hay texto, objeto con `id` y `name` | Objeto cortado | **Either[String, Option[Coleccion]]**: `Option` dentro de `Either` separa "no pertenece a una saga" (`Right(None)`) de "dato dañado" (`Left`) | Cortada → NULL |

Código: [LimpiezaJson.scala#L59-L66](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/LimpiezaJson.scala#L59-L66)

```scala
// Vacío = la película no tiene saga -> Right(None). Cortado -> Left.
def validarColeccion(texto: String): Either[String, Option[Coleccion]] =
  val limpio = Option(texto).map(_.trim).getOrElse("")
  if limpio.isEmpty then Right(None)
  else
    analizarJson(limpio).flatMap { json =>
      json.as[Coleccion].map(Some(_)).left.map(_ => "belongs_to_collection sin id o name válidos")
    }
```

Cómo funciona: si la celda está vacía devuelve `Right(None)` sin leer JSON. Si tiene texto, `flatMap` encadena la conversión y la lectura con Circe, y la colección queda dentro de `Some`.

### Regla 13 — `validarDuplicado` / `marcarDuplicados`

| Columna | Regla | Tipo de error | Tipo usado y por qué | Tratamiento |
|---|---|---|---|---|
| `id` (contexto de la colección) | El id no debe haber aparecido antes en la colección | Fila repetida | **Either**: indica qué id está repetido. El contexto (ids ya vistos) se pasa como `Set` inmutable y `marcarDuplicados` lo acumula con `foldLeft` | Conservar la primera aparición; descartar las siguientes |

Código: [Validaciones.scala#L93-L106](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L93-L106)

```scala
// Si el id ya apareció antes, está repetido (se queda la primera aparición)
def validarDuplicado(id: String, idsVistos: Set[String]): Either[String, String] =
  val limpio = recortar(id)
  if idsVistos.contains(limpio) then Left(s"id $limpio repetido") else Right(limpio)

// Recorre los ids con foldLeft guardando los que ya vio.
// La lista se arma al revés y al final se invierte.
def marcarDuplicados(ids: List[String]): List[Either[String, String]] =
  val (_, resultadosInvertidos) =
    ids.foldLeft((Set.empty[String], List.empty[Either[String, String]])) {
      case ((idsVistos, resultados), id) =>
        (idsVistos + recortar(id), validarDuplicado(id, idsVistos) :: resultados)
    }
  resultadosInvertidos.reverse
```

Cómo funciona: `validarDuplicado` solo revisa si el id ya está en el `Set`. `marcarDuplicados` recorre los ids con `foldLeft` llevando dos cosas: los ids vistos y los resultados. Como cada resultado se agrega al inicio (`::`), al final se invierte la lista.

### Función auxiliar — `convertirLiteralPython`

Base de las tres reglas JSON. Reconoce cada token (cadena con comillas simples, cadena con comillas dobles, `None`, `True`, `False`) y solo convierte ese token; por eso `"O'Reilly"` y `"'Hatchet' Harry Lonsdale"` se conservan. Además transforma `\'` → `'`, `"` → `\"` y `\xHH` → `\u00HH`. Antes de implementarla se comprobó con un script en Python que, sobre todas las columnas JSON del archivo, produce el mismo resultado que el intérprete de literales de Python.

Código: [LimpiezaJson.scala#L24-L50](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/LimpiezaJson.scala#L24-L50)

```scala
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
```

Cómo funciona: `replaceAllIn` recorre el texto con `patronToken` y cambia cada token por separado. Dentro de cada cadena, `convertirInteriorCadena` arregla las comillas y los escapes `\xHH`.

---

## 3. Pruebas de las reglas

Comando: `sbt "runMain pruebas.PruebasReglas"` · Código: [PruebasReglas.scala](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/pruebas/PruebasReglas.scala)

Las entradas marcadas con un id salen de la colección de prueba (valores reales copiados del CSV); las marcadas como *construida* cubren casos que no aparecen en el dataset (por ejemplo, un título nulo). `"x" + N espacios` indica el relleno real de la celda. Cada caso se verifica con `assert`.

| Función | Entrada | Resultado obtenido | Caso |
|---|---|---|---|
| `validarId` | `"100"` + 97 espacios [id 100] | `Right(100)` | válido |
| `validarId` | `"1963-07-31"` [lo que queda en la posición de `id` al leer por líneas el registro 108869] | `Left(id no numérico: '1963-07-31')` | inválido |
| `validarId` | `""` [construida] | `Left(id vacío)` | inválido |
| `normalizarTitulo` | `"Lock, Stock and Two Smoking Barrels"` + 37 espacios [id 100] | `Success(Lock, Stock and Two Smoking Barrels)` | válido |
| `normalizarTitulo` | `"L'Antisémite"` + 60 espacios [id 101352] | `Success(L'Antisémite)` | válido |
| `normalizarTitulo` | `null` [construida] | `Failure(java.lang.NullPointerException: título nulo)` | inválido |
| `normalizarTitulo` | `"   "` [construida] | `Failure(java.lang.IllegalArgumentException: título vacío)` | inválido |
| `limpiarBudget` | `"1350000"` [id 100] | `Some(1350000)` | válido |
| `limpiarBudget` | `"0"` [id 100287] | `None` | inválido |
| `limpiarRevenue` | `"3897569"` [id 100] | `Some(3897569)` | válido |
| `limpiarRevenue` | `"0"` [id 101352] | `None` | inválido |
| `validarFecha` | `"1998-03-05"` [id 100] | `Right(1998-03-05)` | válido |
| `validarFecha` | `""` [id 118013] | `Left(fecha vacía)` | inválido |
| `validarFecha` | `"05/03/1998"` [construida, ejemplo de la guía] | `Left(fecha inválida: '05/03/1998')` | inválido |
| `validarDuracion` | `"105"` [id 100] | `Some(105)` | válido |
| `validarDuracion` | `"0"` [id 100287] | `None` | inválido |
| `validarDuracion` | 15 espacios [id 139909] | `None` | inválido |
| `validarCalificacion` | `("7.5", "1671")` [id 100] | `Right(7.5)` | válido |
| `validarCalificacion` | `("0", "0")` [id 100287] | `Left(sin votos: el 0 no es una calificación real)` | inválido |
| `validarCalificacion` | `("12.5", "10")` [construida] | `Left(vote_average fuera de rango [0, 10]: '12.5')` | inválido |
| `normalizarEstado` | `"Released"` [id 100] | `Right(Released)` | válido |
| `normalizarEstado` | `"Post Pro"` [id 106136] | `Right(Post Production)` | corregido |
| `normalizarEstado` | `"In Produ"` [id 138122] | `Right(In Production)` | corregido |
| `normalizarEstado` | 8 espacios [id 103751] | `Left(estado vacío)` | inválido |
| `normalizarEstado` | `"P"` [construida] | `Left(estado ambiguo: 'P' (Planned, Post Production))` | inválido |
| `validarImdbId` | `"tt0120735"` [id 100] | `Some(tt0120735)` | válido |
| `validarImdbId` | 9 espacios [id 118013] | `None` | inválido |
| `validarGeneros` | `"[{'id': 35, 'name': 'Comedy'}, {'id': 80, 'name': 'Crime'}]"` + 105 espacios [id 100] | `Right(List(Genero(35,Comedy), Genero(80,Crime)))` | válido |
| `validarGeneros` | `"[]"` + 162 espacios [id 103751] | `Right(List())` | válido (arreglo vacío) |
| `validarGeneros` | `"[{'id': 12, 'name': 'Adventure'}, … 'Science Fiction'}"` [id 100089, cortado] | `Left(JSON mal formado (exhausted input))` | inválido |
| `validarIdiomas` | `"[{'iso_639_1': 'en', 'name': 'English'}]"` + 121 espacios [id 100] | `Right(List(Idioma(en,English)))` | válido |
| `validarIdiomas` | `"[{'iso_639_1': 'pt', 'name': 'Português'}, … 'Español'}, {'"` [id 105833, cortado] | `Left(JSON mal formado (expected " got ''' (line 1, column 161)))` | inválido |
| `validarColeccion` | 159 espacios [id 100, sin saga] | `Right(None)` | válido |
| `validarColeccion` | `"{'id': 96665, 'name': 'Dumb and Dumber Collection', …}"` [id 100042] | `Right(Some(Coleccion(96665,Dumb and Dumber Collection)))` | válido |
| `validarColeccion` | `"{'id': 91697, … 'backdrop_path': '/1ynqKxPc4sgDdweAItGt4QL"` [id 105077, cortado] | `Left(JSON mal formado (expected json value got ''/1ynq...' (line 1, column 135)))` | inválido |
| `convertirLiteralPython` | elemento de `cast` [id 100] con `"'Hatchet' Harry Lonsdale"` | `{"cast_id": 24, "character": "'Hatchet' Harry Lonsdale", …, "profile_path": "/m9CqdPkzxVgOEMSdBCX0LqECNzu.jpg"}` | válido |
| `convertirLiteralPython` | elemento de `cast` [id 100] con `'profile_path': None` | `{"cast_id": 23, "character": "Little Chris", …, "profile_path": null}` | válido |
| `convertirLiteralPython` | elemento de `keywords` [id 107246] con `\xa0` | `{"id": 173244, "name": "waiterss\u00a0"}` | válido |
| `validarDuplicado` | (`"100"` + 97 espacios, `Set()`) [id 100] | `Right(100)` | válido |
| `validarDuplicado` | (`"102051"` + 94 espacios, `Set("102051")`) [línea 53] | `Left(id 102051 repetido)` | inválido |
| `marcarDuplicados` | ids de las líneas 52, 53 y 2 | `List(Right(102051), Left(id 102051 repetido), Right(100))` | mixto |

Además, `PruebasReglas` comprueba el procesamiento de la colección completa: los conteos de las 13 reglas (sección 6), que se apliquen las 13 reglas, que válidos + inválidos = 19 en cada regla y que los únicos registros sin fallos sean 100, 100042 y 155. Los conteos esperados se calcularon aparte, sin el código Scala.

Resultado final de la ejecución:

```text
57 comprobaciones: 57 correctas, 0 fallidas
[success] Total time: 1 s, completed 6 dic 2026 15:21:25
```

---

## 4. Colección de prueba

Código: [DatosPrueba.scala](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/pruebas/DatosPrueba.scala) · Datos: [`data/muestra.csv`](../data/muestra.csv)

La colección tiene **19 registros reales**. `data/muestra.csv` contiene el encabezado y esas 19 líneas físicas copiadas byte a byte del dataset (las 28 columnas). `DatosPrueba.scala` copia, sin modificar y con su relleno de espacios, las 13 columnas que usan las reglas. Se mantienen ambas copias porque la guía pide la muestra en `data/` y la colección en el código, y este avance todavía no lee archivos (la lectura del CSV corresponde a PFR-03); se comprobó con un script aparte que los 13 campos de cada registro de `DatosPrueba.scala` coinciden con `data/muestra.csv`. Se eligieron 14 filas de las primeras 200 y 5 posteriores para cubrir problemas que no aparecen al inicio del archivo (fecha e `imdb_id` vacíos, `status` cortado, `runtime` vacío) y un segundo registro completo con saga.

| # | Línea física | id | Película | Problemas que incluye |
|---|---|---|---|---|
| 1 | 2 | 100 | Lock, Stock and Two Smoking Barrels | Ninguno (registro correcto; solo relleno de espacios) |
| 2 | 3 | 100010 | Flight Command | `budget` y `revenue` en 0 |
| 3 | 4 | 100017 | Hounded | `budget` y `revenue` en 0 |
| 4 | 6 | 100042 | Dumb and Dumber To | Ninguno (correcto, con saga válida) |
| 5 | 9 | 100089 | Nazis at the Center of the Earth | `genres` cortado; `budget`/`revenue` en 0 |
| 6 | 20 | 100287 | My Avatar and Me | `runtime` 0; `vote_average` 0 sin votos; `budget`/`revenue` en 0 |
| 7 | 34 | 101352 | L'Antisémite | `revenue` 0 con `budget` válido; `runtime` 0; sin votos; apóstrofo y tilde en el título |
| 8 | 52 | 102051 | Unicorn City | Primera aparición del id duplicado; `budget`/`revenue` en 0 |
| 9 | 53 | 102051 | Unicorn City | Fila repetida (idéntica a la línea 52) |
| 10 | 110 | 103751 | Täällä Pohjantähden alla II | `status` vacío; `runtime` 0; `genres` = `[]` (vacío válido) |
| 11 | 152 | 105001 | Iceman | `genres` cortado (termina en coma) |
| 12 | 154 | 105077 | Battlestar Galactica: The Plan | `belongs_to_collection` cortado |
| 13 | 192 | 105833 | Farewell to the Summer Light | `spoken_languages` cortado |
| 14 | 200 | 105965 | Beverly Hills Chihuahua 3 - Viva La Fiesta! | `spoken_languages` y `belongs_to_collection` cortados |
| 15 | 209 | 106136 | From Above | `status` = `Post Pro` |
| 16 | 572 | 118013 | Endeavour | `release_date` e `imdb_id` vacíos |
| 17 | 1176 | 138122 | Student of the Year | `status` = `In Produ` |
| 18 | 1228 | 139909 | Aurinkotuuli | `release_date` vacía; `runtime` vacío; sin votos |
| 19 | 1633 | 155 | The Dark Knight | Ninguno (correcto, con saga válida) |

---

## 5. Aplicación con funciones de orden superior

Ninguna parte del programa usa `for`, `while` ni `var`. Las reglas se tratan como valores: se pasan como funciones a constructores que las adaptan a la colección, y el controlador las aplica y cuenta de forma uniforme.

| Función de orden superior | Dónde | Función que recibe | Para qué sirve |
|---|---|---|---|
| `ReglaValidacion.conEither` / `conOption` / `conTry` | [ReglaValidacion.scala#L14-L45](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/models/ReglaValidacion.scala#L14-L45) | Anónima: `pelicula => Validaciones.validarId(pelicula.id)` | Recibir una regla como función y adaptarla a un resultado común `Either[String, String]` |
| `map` | `porRegistro` en ReglaValidacion.scala | La regla recibida (`regla`) | Aplicar una regla a cada película de la colección |
| `map` | [PeliculaController.scala#L42-L55](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L42-L55) | Anónima: `regla => regla.evaluar(coleccion)` | Aplicar todas las reglas del catálogo a la colección |
| `zip` + `map` | PeliculaController.scala#L48-L53 | Anónima con dos parámetros: `(regla, resultados) => contarRegla(regla, resultados)` | Combinar cada regla con sus resultados y contarlos |
| `transpose` | PeliculaController.scala#L53 | — | Pasar de "resultados por regla" a "resultados por película" |
| `foldLeft` | [PeliculaController.scala#L57-L63](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L57-L63) | Anónima con `case` sobre `Right`/`Left` | Contar válidos e inválidos de una regla en una sola pasada |
| `foldLeft` | [Validaciones.scala#L98-L106](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/utils/Validaciones.scala#L98-L106) | Anónima que llama a la nombrada `validarDuplicado` | Recorrer los ids acumulando el `Set` de ids vistos |
| `flatMap` | [PeliculaController.scala#L65-L71](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L65-L71) | Anónima: `(regla, resultado) => resultado.left.toOption.map(...)` | Reunir solo los motivos de las reglas incumplidas (descarta los `Right`) |
| `filter` | `normalizarEstado` (Validaciones.scala#L84) | Anónima: `estado => estado.startsWith(limpio)` | Buscar los estados conocidos que empiezan con el valor cortado |
| `filter` | `validarImdbId` (Validaciones.scala#L91) | Nombrada: `patronImdbId.matches` | Aceptar solo códigos con el formato `tt` + dígitos |
| `filter` / `flatMap` | [ConsolaView.scala#L13-L30](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/views/ConsolaView.scala#L13-L30) | Anónima `_.fallos.nonEmpty`; nombradas `formatearRegla`, `formatearDetalle` | Elegir los registros con problemas y convertir resultados en líneas de texto |
| `count` | [ResultadoValidacion.scala#L22](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/models/ResultadoValidacion.scala#L22) | Anónima: `_.fallos.isEmpty` | Contar los registros que cumplen todas las reglas |
| `flatMap`, `filterOrElse`, `toRight`, `filter` sobre `Option`/`Either` | Reglas de Validaciones.scala y LimpiezaJson.scala | Anónimas (por ejemplo, `_ > 0`) | Encadenar pasos de validación sin `if` anidados ni excepciones |

Funciones nombradas que se pasan como valor: `formatearRegla`, `formatearDetalle`, `patronImdbId.matches`, `mostrar` (en `casos.foreach(mostrar)`), y las reglas de `Validaciones`/`LimpiezaJson`, que se envuelven en funciones anónimas dentro del catálogo [PeliculaController.scala#L8-L40](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L8-L40).

### Extractos del código

**Catálogo de reglas** · [PeliculaController.scala#L9-L11](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L9-L11)

```scala
val reglas: List[ReglaValidacion] = List(
  ReglaValidacion.conEither("validarId", "id")(pelicula => Validaciones.validarId(pelicula.id)),
  ReglaValidacion.conTry("normalizarTitulo", "title")(pelicula => Validaciones.normalizarTitulo(pelicula.title)),
```

Cómo funciona: cada regla se registra con una función anónima que recibe la película y llama a la regla pura con la columna que le toca. El catálogo sigue igual con las 13 reglas.

**Adaptar una regla (`conOption`) y aplicarla a cada película (`porRegistro`)** · [ReglaValidacion.scala#L23-L27](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/models/ReglaValidacion.scala#L23-L27) y [ReglaValidacion.scala#L41-L45](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/models/ReglaValidacion.scala#L41-L45)

```scala
// None no trae motivo, por eso se pasa uno
def conOption[A](nombre: String, columna: String, motivoAusencia: String)(
    regla: PeliculaCruda => Option[A]
): ReglaValidacion =
  porRegistro(nombre, columna, "Option")(pelicula => regla(pelicula).map(_.toString).toRight(motivoAusencia))
```

```scala
// Aplica la regla a cada película con map
private def porRegistro(nombre: String, columna: String, tipo: String)(
    regla: PeliculaCruda => Either[String, String]
): ReglaValidacion =
  ReglaValidacion(nombre, columna, tipo, coleccion => coleccion.map(regla))
```

Cómo funciona: `conOption` recibe la regla como parámetro (`PeliculaCruda => Option[A]`) y la envuelve en otra función que cambia el `None` por `Left(motivoAusencia)`. `porRegistro` aplica esa función a cada película con `map`.

**Aplicar todas las reglas a la colección** · [PeliculaController.scala#L42-L55](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L42-L55)

```scala
// Aplica todas las reglas y arma el resumen
def validarColeccion(coleccion: List[PeliculaCruda]): ResumenValidacion =
  // Una lista de resultados por cada regla
  val resultadosPorRegla: List[List[Either[String, String]]] =
    reglas.map(regla => regla.evaluar(coleccion))

  val conteos: List[ResultadoRegla] =
    reglas.zip(resultadosPorRegla).map((regla, resultados) => contarRegla(regla, resultados))

  // transpose los voltea: una lista por cada película
  val detalles: List[DetalleRegistro] =
    coleccion.zip(resultadosPorRegla.transpose).map((pelicula, resultados) => describirRegistro(pelicula, resultados))

  ResumenValidacion(coleccion.size, conteos, detalles)
```

Cómo funciona: `map` aplica cada regla a la colección y deja una lista de resultados por regla. `zip` une cada regla con sus resultados para contarlos, y `transpose` voltea la lista para tener los resultados de cada película.

**Contar válidos e inválidos** · [PeliculaController.scala#L57-L63](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L57-L63)

```scala
// Cuenta válidos (Right) e inválidos (Left) con foldLeft
private def contarRegla(regla: ReglaValidacion, resultados: List[Either[String, String]]): ResultadoRegla =
  val (validos, invalidos) = resultados.foldLeft((0, 0)) {
    case ((validosAcumulados, invalidosAcumulados), Right(_)) => (validosAcumulados + 1, invalidosAcumulados)
    case ((validosAcumulados, invalidosAcumulados), Left(_))  => (validosAcumulados, invalidosAcumulados + 1)
  }
  ResultadoRegla(regla.nombre, regla.columna, regla.tipo, validos, invalidos)
```

Cómo funciona: `foldLeft` empieza en `(0, 0)` y por cada resultado suma 1 a los válidos si es `Right` o a los inválidos si es `Left`. Cuenta en una sola pasada y sin `var`.

**Motivos de cada registro** · [PeliculaController.scala#L65-L71](https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/919b05e0fa1825d01229d44655b00f913810b7ff/src/main/scala/controllers/PeliculaController.scala#L65-L71)

```scala
// Junta los motivos de las reglas que falló la película (flatMap descarta los Right)
private def describirRegistro(pelicula: PeliculaCruda, resultados: List[Either[String, String]]): DetalleRegistro =
  val fallos = reglas.zip(resultados).flatMap { (regla, resultado) =>
    resultado.left.toOption.map(motivo => s"${regla.nombre}: $motivo")
  }
  val titulo = Validaciones.normalizarTitulo(pelicula.title).getOrElse("(sin título)")
  DetalleRegistro(pelicula.id.trim, titulo, fallos)
```

Cómo funciona: `left.toOption` da `Some(motivo)` solo en los `Left`; con `flatMap` los `None` desaparecen y quedan solo las reglas que la película no cumplió.

---

## 6. Resultados por regla

Comando: `sbt run` (equivale a `sbt "runMain Main"`). Salida real sobre la colección de 19 registros:

| Regla | Columna | Tipo | Válidos | Inválidos | Total |
|---|---|---|---:|---:|---:|
| `validarId` | id | Either | 19 | 0 | 19 |
| `normalizarTitulo` | title | Try | 19 | 0 | 19 |
| `limpiarBudget` | budget | Option | 4 | 15 | 19 |
| `limpiarRevenue` | revenue | Option | 3 | 16 | 19 |
| `validarFecha` | release_date | Either | 17 | 2 | 19 |
| `validarDuracion` | runtime | Option | 15 | 4 | 19 |
| `validarCalificacion` | vote_average | Either | 16 | 3 | 19 |
| `normalizarEstado` | status | Either | 18 | 1 | 19 |
| `validarImdbId` | imdb_id | Option | 18 | 1 | 19 |
| `validarGeneros` | genres | Either | 17 | 2 | 19 |
| `validarIdiomas` | spoken_languages | Either | 17 | 2 | 19 |
| `validarColeccion` | belongs_to_collection | Either | 17 | 2 | 19 |
| `validarDuplicado` | id | Either | 18 | 1 | 19 |

Registros que cumplen todas las reglas: **3 de 19** (ids 100, 100042 y 155).

Observaciones:

- `validarId` y `normalizarTitulo` no tienen inválidos en la colección: en el dataset el problema real de estas columnas es el relleno de espacios, que las reglas limpian. Sus casos inválidos se comprueban en la sección 3.
- `normalizarEstado` cuenta como válidos los dos estados corregidos (`Post Pro` y `In Produ`); el único inválido es el estado vacío de 103751.
- La mayoría de registros "con problemas" solo tienen `budget`/`revenue` en 0: no se descartan, esos campos quedarán en NULL.

Extracto de la salida de consola:

```text
RESULTADOS POR REGLA - colección de prueba
Registros evaluados: 19
--------------------------------------------------------------------------------------
Regla                | Columna               | Tipo   | Válidos | Inválidos | Total
--------------------------------------------------------------------------------------
validarId            | id                    | Either |      19 |         0 |    19
normalizarTitulo     | title                 | Try    |      19 |         0 |    19
limpiarBudget        | budget                | Option |       4 |        15 |    19
limpiarRevenue       | revenue               | Option |       3 |        16 |    19
validarFecha         | release_date          | Either |      17 |         2 |    19
validarDuracion      | runtime               | Option |      15 |         4 |    19
validarCalificacion  | vote_average          | Either |      16 |         3 |    19
normalizarEstado     | status                | Either |      18 |         1 |    19
validarImdbId        | imdb_id               | Option |      18 |         1 |    19
validarGeneros       | genres                | Either |      17 |         2 |    19
validarIdiomas       | spoken_languages      | Either |      17 |         2 |    19
validarColeccion     | belongs_to_collection | Either |      17 |         2 |    19
validarDuplicado     | id                    | Either |      18 |         1 |    19
--------------------------------------------------------------------------------------
Registros que cumplen todas las reglas: 3 de 19

DETALLE DE REGISTROS CON PROBLEMAS (16)
  id 100287 - My Avatar and Me
      * limpiarBudget: 0 o no numérico: dato faltante (NULL)
      * limpiarRevenue: 0 o no numérico: dato faltante (NULL)
      * validarDuracion: 0 o vacío: duración desconocida (NULL)
      * validarCalificacion: sin votos: el 0 no es una calificación real
  id 102051 - Unicorn City
      * limpiarBudget: 0 o no numérico: dato faltante (NULL)
      * limpiarRevenue: 0 o no numérico: dato faltante (NULL)
      * validarDuplicado: id 102051 repetido
  id 105965 - Beverly Hills Chihuahua 3 - Viva La Fiesta!
      * limpiarBudget: 0 o no numérico: dato faltante (NULL)
      * limpiarRevenue: 0 o no numérico: dato faltante (NULL)
      * validarIdiomas: JSON mal formado (exhausted input)
      * validarColeccion: JSON mal formado (expected json value got ''/jOIk...' (line 1, column 129))
  id 139909 - Aurinkotuuli
      * limpiarBudget: 0 o no numérico: dato faltante (NULL)
      * limpiarRevenue: 0 o no numérico: dato faltante (NULL)
      * validarFecha: fecha vacía
      * validarDuracion: 0 o vacío: duración desconocida (NULL)
      * validarCalificacion: sin votos: el 0 no es una calificación real
  ... (se omiten los demás registros; la salida completa se obtiene con sbt run)
```
