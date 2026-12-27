# Modelo lógico relacional (BD-07, BD-08 y BD-09)

Paso del [modelo entidad-relación](../modelo_entidad_relacion/README.md) (BD-05) al modelo relacional, análisis de dependencias funcionales, normalización hasta 3FN y diseño físico en MySQL 8.4. El script que crea la base es [`sql/01_crear_base.sql`](../../sql/01_crear_base.sql).

| Archivo | Para qué |
|---|---|
| [`modelo_logico.png`](modelo_logico.png) | Modelo lógico (BD-07): tablas, claves y relaciones, sin tipos (3275 × 1798 px) |
| [`modelo_fisico.png`](modelo_fisico.png) | Modelo final en 3FN (BD-09): lo mismo con el tipo de MySQL de cada columna (4075 × 1798 px) |
| [`modelo_logico.svg`](modelo_logico.svg) y [`modelo_fisico.svg`](modelo_fisico.svg) | Los mismos diagramas en vectorial (no pierden calidad al ampliar) |
| [`modelo_logico.drawio`](modelo_logico.drawio) | Archivo editable: se abre en [diagrams.net](https://app.diagrams.net) (*File → Open from → Device*) |

![Modelo lógico relacional](modelo_logico.png)

Los diagramas siguen el estilo de un diagrama EER de MySQL Workbench. La llave amarilla marca la clave primaria, el rombo rojo una clave foránea y el rombo azul las demás columnas; el rombo relleno es `NOT NULL` y el vacío admite `NULL`. La línea continua es una relación identificadora (la clave foránea es parte de la clave primaria, como en las tablas intermedias) y la punteada, una no identificadora. En cada extremo, el símbolo más cercano a la tabla es el máximo (raya = uno, pata de gallo = muchos) y el otro el mínimo (círculo = cero, raya = uno). Son las mismas cardinalidades del modelo E/R.

## 1. Esquema relacional

Clave primaria en **negrita** y clave foránea en *cursiva* (→ tabla a la que apunta).

```text
idioma                 (iso_639_1, name)
pais                   (iso_3166_1, name)
genero                 (id, name)
compania               (id, name)
palabra_clave          (id, name)
coleccion              (id, name, poster_path, backdrop_path)
persona                (id, name, gender, profile_path)
usuario                (user_id)
pelicula               (id, imdb_id, title, original_title, original_language → idioma, overview, tagline,
                        homepage, poster_path, release_date, runtime, budget, revenue, popularity,
                        vote_average, vote_count, status, adult, video, coleccion_id → coleccion)
pelicula_genero        (pelicula_id → pelicula, genero_id → genero)
pelicula_compania      (pelicula_id → pelicula, compania_id → compania)
pelicula_pais          (pelicula_id → pelicula, iso_3166_1 → pais)
pelicula_idioma        (pelicula_id → pelicula, iso_639_1 → idioma)
pelicula_palabra_clave (pelicula_id → pelicula, palabra_clave_id → palabra_clave)
actuacion              (credit_id, pelicula_id → pelicula, persona_id → persona, cast_id, character_name, cast_order)
trabajo                (credit_id, pelicula_id → pelicula, persona_id → persona, department, job)
calificacion           (pelicula_id → pelicula, user_id → usuario, rating, timestamp)
```

| Tabla | Clave primaria | Claves foráneas |
|---|---|---|
| idioma, pais, genero, compania, palabra_clave, coleccion, persona, usuario | **iso_639_1**, **iso_3166_1**, **id** o **user_id** | — |
| pelicula | **id** | *original_language* → idioma, *coleccion_id* → coleccion |
| pelicula_genero, pelicula_compania, pelicula_pais, pelicula_idioma, pelicula_palabra_clave | **(*pelicula_id*, *segunda columna*)** | las dos columnas |
| actuacion, trabajo | **credit_id** | *pelicula_id* → pelicula, *persona_id* → persona |
| calificacion | **(*pelicula_id*, *user_id*)** | las dos columnas |

## 2. Reglas de transformación aplicadas (BD-07)

| Regla | Qué dice | Dónde se aplicó |
|---|---|---|
| R1. Entidad → tabla | Cada entidad es una tabla y su identificador es la clave primaria. | Las 11 entidades: pelicula, coleccion, genero, compania, pais, idioma, palabra_clave, persona, actuacion, trabajo, usuario |
| R2. Relación 1:N → clave foránea | La clave del lado 1 pasa como clave foránea al lado N. Si la participación del lado N es parcial, la FK admite NULL. | Pertenece (*coleccion_id*, NULL), IdiomaOriginal (*original_language*, NULL), TieneReparto e Interpreta (actuacion), TieneEquipo y Desempena (trabajo), todas NOT NULL |
| R3. Relación M:N → tabla intermedia | Tabla nueva con las claves de las dos entidades como FK; las dos juntas son la clave primaria. | TieneGenero, Produce, ProducidaEn, Habla y Describe (5 tablas `pelicula_*`) y Califica (calificacion) |
| R4. Atributos de la relación | Los atributos de una relación M:N van en su tabla intermedia. | `rating` y `timestamp` de Califica → calificacion |
| R5. Opcionalidad | Atributo opcional (O) → columna NULL; obligatorio → NOT NULL. | Ej. budget, revenue, runtime y vote_average admiten NULL (el 0 era dato faltante) |
| R6. Atributo multivaluado o compuesto → tabla | Cada lista JSON se separa en su propia tabla (ver tabla 14). | genres, production_companies, production_countries, spoken_languages, keywords, cast, crew, ratings y belongs_to_collection |

**Nombres.** Tablas en singular y en español, como las entidades; columnas con el nombre que tienen en el dataset; claves foráneas `<tabla>_id`; todo en minúsculas con `_`. Se cambiaron tres nombres: `character` → `character_name` y `order` → `cast_order` (son palabras reservadas de MySQL) y `userId` → `user_id` (mismo estilo que el resto).

### Tabla 13. Tablas y claves del modelo lógico

| Tabla | Atributos | Clave primaria | Claves foráneas → tabla referenciada | Regla de transformación aplicada |
|---|---|---|---|---|
| pelicula | id, imdb_id, title, original_title, original_language, overview, tagline, homepage, poster_path, release_date, runtime, budget, revenue, popularity, vote_average, vote_count, status, adult, video, coleccion_id | id | original_language → idioma; coleccion_id → coleccion | R1 (entidad Pelicula); R2 (Pertenece e IdiomaOriginal) |
| coleccion | id, name, poster_path, backdrop_path | id | — | R1, R6 (belongs_to_collection) |
| genero | id, name | id | — | R1, R6 (genres) |
| compania | id, name | id | — | R1, R6 (production_companies) |
| pais | iso_3166_1, name | iso_3166_1 | — | R1, R6 (production_countries) |
| idioma | iso_639_1, name | iso_639_1 | — | R1, R6 (spoken_languages y original_language) |
| palabra_clave | id, name | id | — | R1, R6 (keywords) |
| persona | id, name, gender, profile_path | id | — | R1, R6 (cast y crew) |
| usuario | user_id | user_id | — | R1, R6 (ratings) |
| pelicula_genero | pelicula_id, genero_id | (pelicula_id, genero_id) | pelicula_id → pelicula; genero_id → genero | R3 (TieneGenero) |
| pelicula_compania | pelicula_id, compania_id | (pelicula_id, compania_id) | pelicula_id → pelicula; compania_id → compania | R3 (Produce) |
| pelicula_pais | pelicula_id, iso_3166_1 | (pelicula_id, iso_3166_1) | pelicula_id → pelicula; iso_3166_1 → pais | R3 (ProducidaEn) |
| pelicula_idioma | pelicula_id, iso_639_1 | (pelicula_id, iso_639_1) | pelicula_id → pelicula; iso_639_1 → idioma | R3 (Habla) |
| pelicula_palabra_clave | pelicula_id, palabra_clave_id | (pelicula_id, palabra_clave_id) | pelicula_id → pelicula; palabra_clave_id → palabra_clave | R3 (Describe) |
| actuacion | credit_id, pelicula_id, persona_id, cast_id, character_name, cast_order | credit_id | pelicula_id → pelicula; persona_id → persona | R1 (entidad Actuacion); R2 (TieneReparto e Interpreta) |
| trabajo | credit_id, pelicula_id, persona_id, department, job | credit_id | pelicula_id → pelicula; persona_id → persona | R1 (entidad Trabajo); R2 (TieneEquipo y Desempena) |
| calificacion | pelicula_id, user_id, rating, timestamp | (pelicula_id, user_id) | pelicula_id → pelicula; user_id → usuario | R3 y R4 (Califica) |

### Tabla 14. Transformación de atributos JSON a tablas

| Atributo JSON | Estructura en el dataset | Tabla(s) de destino | Relación resultante |
|---|---|---|---|
| `genres` | Lista de `{'id', 'name'}` (literal de Python) | genero + pelicula_genero | N:M |
| `production_companies` | Lista de `{'name', 'id'}` | compania + pelicula_compania | N:M |
| `production_countries` | Lista de `{'iso_3166_1', 'name'}` | pais + pelicula_pais | N:M |
| `spoken_languages` | Lista de `{'iso_639_1', 'name'}` | idioma + pelicula_idioma | N:M |
| `original_language` (texto, no JSON) | Un código ISO 639-1 | columna FK en pelicula → idioma | N:1 |
| `belongs_to_collection` | Un objeto `{'id', 'name', 'poster_path', 'backdrop_path'}` o vacío | coleccion + FK `coleccion_id` en pelicula | N:1 |
| `keywords` | Lista de `{'id', 'name'}` | palabra_clave + pelicula_palabra_clave | N:M |
| `cast` | Lista de `{'cast_id', 'character', 'credit_id', 'gender', 'id', 'name', 'order', 'profile_path'}` | persona + actuacion | 1:N de pelicula a actuacion y 1:N de persona a actuacion (N:M entre película y persona) |
| `crew` | Lista de `{'credit_id', 'department', 'gender', 'id', 'job', 'name', 'profile_path'}` | persona + trabajo | 1:N de pelicula a trabajo y 1:N de persona a trabajo (N:M entre película y persona) |
| `ratings` | Lista JSON estándar de `{"userId", "rating", "timestamp"}`; en 489 películas es un objeto suelto | usuario + calificacion | N:M (con atributos) |

**Cómo se pasan los datos** (`exportacion/ExportadorCsv.scala`). Cada lista se lee con circe después de convertir el literal de Python a JSON (`LimpiezaJson.convertirLiteralPython`). Si una lista viene cortada por el ancho fijo del dataset, se quedan sus elementos completos (`recuperarLista`). Cada catálogo guarda un elemento por clave: se usa la primera aparición y, si le falta un dato opcional (por ejemplo, el `backdrop_path` de una colección cortada), se completa con la siguiente aparición que lo tenga. Los idiomas que solo aparecen en `original_language` (`ab`) se agregan a idioma sin nombre, para que la clave foránea no falle.

## 3. Dependencias funcionales y anomalías (BD-08)

### 3.1 Punto de partida: el archivo del dataset

El CSV es una sola tabla de 28 columnas, `PELICULA_CSV(adult, belongs_to_collection, budget, genres, ..., cast, crew, ratings)`:

- **No está en 1FN.** Ocho celdas guardan listas (`genres`, `production_companies`, `production_countries`, `spoken_languages`, `keywords`, `cast`, `crew`, `ratings`) y `belongs_to_collection` guarda un objeto con cuatro campos. Además, `id` no identifica la fila: 78 filas repiten el id de otra.
- **Si se aplanara a 1FN** (una fila por cada combinación película–género–compañía–...), la clave sería compuesta y aparecerían dependencias parciales, por ejemplo `genero_id → genero_name` o `id → title, budget, ...`: **incumple 2FN**.
- **Hay dependencias transitivas**, por ejemplo `id → coleccion_id → coleccion_name` o `credit_id → persona_id → persona_name`: **incumple 3FN**.

### 3.2 Anomalías con datos reales del dataset

| Anomalía | Ejemplo real |
|---|---|
| Actualización | El nombre de la persona 72932 aparece como *Ryuhei Matsuda* en una película y como *松田龙平* en otra; las personas 936, 3363 y 29986 traen una foto distinta según la película. Al repetir los datos en cada crédito, ya quedaron inconsistentes. Igual, *Drama* está escrito en 1 571 películas y *Warner Bros.* en 126: cambiar el nombre obliga a tocar todas esas filas. |
| Inserción | No se puede registrar un género, una compañía, una colección o un usuario si no hay una película a la que pegarlos: en el archivo todo vive dentro de la fila de una película. |
| Eliminación | 217 colecciones tienen una sola película y 22 292 usuarios calificaron una sola película: al borrar esa película se pierde la colección o el usuario. |

### Tabla 15. Dependencias funcionales por tabla (modelo final)

Las claves candidatas se comprobaron con los datos ya limpios (ver la nota debajo de la tabla).

| Tabla | Dependencias funcionales (X → Y) | Claves candidatas | Forma normal que incumple |
|---|---|---|---|
| pelicula | id → imdb_id, title, original_title, original_language, overview, tagline, homepage, poster_path, release_date, runtime, budget, revenue, popularity, vote_average, vote_count, status, adult, video, coleccion_id | {id}. imdb_id es único pero admite NULL (falta en 1 película): queda como clave alterna `UNIQUE` | ninguna |
| coleccion | id → name, poster_path, backdrop_path | {id} | ninguna |
| genero | id → name; name → id | {id}, {name} | ninguna |
| compania | id → name | {id} (21 nombres se repiten con otro id, sin distinguir mayúsculas) | ninguna |
| pais | iso_3166_1 → name; name → iso_3166_1 | {iso_3166_1}, {name} | ninguna |
| idioma | iso_639_1 → name | {iso_639_1} (26 idiomas sin nombre) | ninguna |
| palabra_clave | id → name | {id} (*telephone call* tiene dos ids) | ninguna |
| persona | id → name, gender, profile_path | {id} (los nombres se repiten) | ninguna |
| usuario | (solo la clave) | {user_id} | ninguna |
| pelicula_genero, pelicula_compania, pelicula_pais, pelicula_idioma, pelicula_palabra_clave | solo la dependencia trivial: todas las columnas forman la clave | {pelicula_id, segunda columna} | ninguna |
| actuacion | credit_id → pelicula_id, persona_id, cast_id, character_name, cast_order; (pelicula_id, cast_id) → credit_id | {credit_id}, {pelicula_id, cast_id} | ninguna |
| trabajo | credit_id → pelicula_id, persona_id, department, job; (pelicula_id, persona_id, job) → credit_id, department | {credit_id}, {pelicula_id, persona_id, job} | ninguna |
| calificacion | (pelicula_id, user_id) → rating, timestamp | {pelicula_id, user_id} | ninguna |

Lo que **no** es dependencia (y por eso se dejó así):

- `job → department` no se cumple: 5 de los 384 cargos están en más de un departamento (*Sound Recordist* en Crew y en Sound, *Other* en 8 departamentos). Por eso `department` se queda en trabajo y no sale a otra tabla.
- (pelicula_id, persona_id) no identifica una actuación ni un trabajo: en 76 películas una persona hace más de un personaje y en 1 977 tiene más de un cargo. Por eso la clave es `credit_id`.
- `title` no identifica la película (hay títulos repetidos) y (title, release_date) tampoco sirve porque 6 películas no tienen fecha.

En todas las tablas, cada determinante es una clave candidata: el modelo final está en 3FN (y también en FNBC).

## 4. Normalización (BD-09)

### Tabla 17. Proceso de normalización

| Paso | Tabla original | Dependencia funcional que motiva la descomposición | Tablas resultantes |
|---|---|---|---|
| 1FN | PELICULA_CSV (28 columnas, 3 497 filas) | Las celdas con listas y objetos no son atómicas, y `id` no es clave porque hay 78 filas repetidas | Se quitan las 17 filas rotas y los 78 duplicados (`id` pasa a ser clave). Cada lista sale a su propia tabla con el id de la película: PELICULA(id, columnas simples, campos de la colección), PELICULA_GENERO(id, genero_id, genero_name), PELICULA_COMPANIA(...), PELICULA_PAIS(...), PELICULA_IDIOMA(...), PELICULA_PALABRA(...), REPARTO(credit_id, id, persona_id, persona_name, gender, profile_path, cast_id, character, order), EQUIPO(credit_id, id, persona_id, persona_name, gender, profile_path, department, job), CALIFICACION(id, userId, rating, timestamp) |
| 2FN | PELICULA_GENERO(**id, genero_id**, genero_name) y las otras 4 listas con la misma forma | `genero_id → genero_name`: depende solo de una parte de la clave | genero(id, name) + pelicula_genero(pelicula_id, genero_id). Igual: compania + pelicula_compania, pais + pelicula_pais, idioma + pelicula_idioma, palabra_clave + pelicula_palabra_clave |
| 2FN | CALIFICACION(**id, userId**, rating, timestamp) | `(id, userId) → rating, timestamp` depende de toda la clave: ya está en 2FN | calificacion(pelicula_id, user_id, rating, timestamp). usuario(user_id) sale de la entidad Usuario del E/R, para poder registrar a cada usuario una sola vez y apuntarle con una FK |
| 3FN | PELICULA(**id**, ..., coleccion_id, coleccion_name, coleccion_poster, coleccion_backdrop) | `id → coleccion_id → coleccion_name, poster_path, backdrop_path` (transitiva) | pelicula(..., coleccion_id) + coleccion(id, name, poster_path, backdrop_path) |
| 3FN | REPARTO(**credit_id**, id, persona_id, persona_name, gender, profile_path, cast_id, character, order) | `credit_id → persona_id → name, gender, profile_path` (transitiva) | actuacion(credit_id, pelicula_id, persona_id, cast_id, character_name, cast_order) + persona(id, name, gender, profile_path) |
| 3FN | EQUIPO(**credit_id**, id, persona_id, persona_name, gender, profile_path, department, job) | `credit_id → persona_id → name, gender, profile_path` (transitiva). `job → department` no se cumple, así que department se queda | trabajo(credit_id, pelicula_id, persona_id, department, job) + persona (la misma tabla del reparto) |

**No se pierde información.** En cada descomposición la columna común es clave de una de las dos tablas (por ejemplo `genero_id` es la clave de genero y `persona_id` la de persona), así que con un JOIN se vuelve a armar la tabla original sin filas de más ni de menos. Lo que no estaba en el dataset no se inventa: las listas cortadas conservan sus elementos completos y los datos faltantes quedan en NULL.

El modelo del inicio ya está en 3FN. Con los tipos de MySQL de cada columna queda así (figura 4 del informe):

![Modelo final en 3FN con los tipos de MySQL](modelo_fisico.png)

## 5. Diseño físico en MySQL 8.4 (BD-09)

Base `peliculas_db`, motor InnoDB, juego de caracteres `utf8mb4` (hay títulos y nombres en chino, japonés, cirílico, árabe...). Los largos se eligieron con el máximo que tiene cada columna en el dataset limpio, más un margen.

### Tabla 18. Diccionario de datos

| Tabla | Columna | Tipo MySQL | Long. | PK / FK | NULL | Default | Restricción | Descripción |
|---|---|---|---|---|---|---|---|---|
| idioma | iso_639_1 | CHAR | 2 | PK | No | — | — | Código ISO 639-1 (ej. `en`) |
| idioma | name | VARCHAR | 40 | — | Sí | NULL | — | Nombre del idioma en su propia lengua (máx. 16). 26 códigos no traen nombre |
| pais | iso_3166_1 | CHAR | 2 | PK | No | — | — | Código ISO 3166-1 (ej. `US`) |
| pais | name | VARCHAR | 60 | — | No | — | UNIQUE | Nombre del país (máx. 32) |
| genero | id | INT | — | PK | No | — | — | Id del género en TMDB |
| genero | name | VARCHAR | 30 | — | No | — | UNIQUE | Nombre del género (máx. 15) |
| compania | id | INT | — | PK | No | — | — | Id de la compañía en TMDB |
| compania | name | VARCHAR | 150 | — | No | — | — | Nombre de la compañía (máx. 86) |
| palabra_clave | id | INT | — | PK | No | — | — | Id de la palabra clave en TMDB |
| palabra_clave | name | VARCHAR | 100 | — | No | — | — | Palabra clave (máx. 47) |
| coleccion | id | INT | — | PK | No | — | — | Id de la colección (saga) en TMDB |
| coleccion | name | VARCHAR | 100 | — | No | — | — | Nombre de la colección (máx. 54) |
| coleccion | poster_path | VARCHAR | 64 | — | Sí | NULL | — | Ruta del póster en TMDB (máx. 32) |
| coleccion | backdrop_path | VARCHAR | 64 | — | Sí | NULL | — | Ruta de la imagen de fondo (máx. 32) |
| persona | id | INT | — | PK | No | — | — | Id de la persona en TMDB (hasta 1 907 330) |
| persona | name | VARCHAR | 100 | — | No | — | — | Nombre (máx. 38) |
| persona | gender | TINYINT | — | — | No | — | CHECK (gender IN (0, 1, 2)) | Código de género de TMDB; el dataset no dice qué significa cada número |
| persona | profile_path | VARCHAR | 64 | — | Sí | NULL | — | Ruta de la foto (máx. 32) |
| usuario | user_id | INT | — | PK | No | — | — | Id del usuario que calificó (hasta 270 896) |
| pelicula | id | INT | — | PK | No | — | CHECK (id > 0) | Id de la película en TMDB |
| pelicula | imdb_id | VARCHAR | 10 | — | Sí | NULL | UNIQUE; CHECK (formato `tt` + 7 u 8 dígitos) | Id de IMDb (máx. 9) |
| pelicula | title | VARCHAR | 150 | — | No | — | — | Título (máx. 72) |
| pelicula | original_title | VARCHAR | 150 | — | No | — | — | Título en el idioma original (máx. 72) |
| pelicula | original_language | CHAR | 2 | FK → idioma | Sí | NULL | — | Idioma original |
| pelicula | overview | TEXT | — | — | Sí | NULL | — | Sinopsis (máx. 747) |
| pelicula | tagline | VARCHAR | 300 | — | Sí | NULL | — | Frase promocional (máx. 155) |
| pelicula | homepage | VARCHAR | 255 | — | Sí | NULL | — | Sitio web (máx. 55) |
| pelicula | poster_path | VARCHAR | 64 | — | Sí | NULL | — | Ruta del póster (máx. 32) |
| pelicula | release_date | DATE | — | — | Sí | NULL | — | Fecha de estreno |
| pelicula | runtime | SMALLINT | — | — | Sí | NULL | CHECK (runtime > 0) | Duración en minutos (1 a 877); el 0 pasó a NULL |
| pelicula | budget | BIGINT | — | — | Sí | NULL | CHECK (budget > 0) | Presupuesto en dólares (hasta 380 000 000); el 0 pasó a NULL |
| pelicula | revenue | BIGINT | — | — | Sí | NULL | CHECK (revenue > 0) | Ingresos en dólares (hasta 1 118 888 979); el 0 pasó a NULL |
| pelicula | popularity | DECIMAL | 10,6 | — | No | — | CHECK (popularity >= 0) | Popularidad de TMDB (0 a 123,167259, con 6 decimales) |
| pelicula | vote_average | DECIMAL | 3,1 | — | Sí | NULL | CHECK (0 a 10); CHECK (NULL o vote_count > 0) | Nota promedio de TMDB; sin votos queda NULL |
| pelicula | vote_count | INT | — | — | No | — | CHECK (vote_count >= 0) | Cantidad de votos (hasta 14 075) |
| pelicula | status | VARCHAR | 20 | — | Sí | NULL | CHECK (uno de los 6 estados de TMDB) | Estado: Released, Rumored, Post Production... (máx. 15) |
| pelicula | adult | BOOLEAN | — | — | No | FALSE | — | Película para adultos |
| pelicula | video | BOOLEAN | — | — | No | FALSE | — | Es un video (no se estrenó en cines) |
| pelicula | coleccion_id | INT | — | FK → coleccion | Sí | NULL | — | Saga a la que pertenece |
| pelicula_genero | pelicula_id | INT | — | PK, FK → pelicula | No | — | ON DELETE CASCADE | Película |
| pelicula_genero | genero_id | INT | — | PK, FK → genero | No | — | — | Género de la película |
| pelicula_compania | pelicula_id | INT | — | PK, FK → pelicula | No | — | ON DELETE CASCADE | Película |
| pelicula_compania | compania_id | INT | — | PK, FK → compania | No | — | — | Compañía productora |
| pelicula_pais | pelicula_id | INT | — | PK, FK → pelicula | No | — | ON DELETE CASCADE | Película |
| pelicula_pais | iso_3166_1 | CHAR | 2 | PK, FK → pais | No | — | — | País de producción |
| pelicula_idioma | pelicula_id | INT | — | PK, FK → pelicula | No | — | ON DELETE CASCADE | Película |
| pelicula_idioma | iso_639_1 | CHAR | 2 | PK, FK → idioma | No | — | — | Idioma que se habla en la película |
| pelicula_palabra_clave | pelicula_id | INT | — | PK, FK → pelicula | No | — | ON DELETE CASCADE | Película |
| pelicula_palabra_clave | palabra_clave_id | INT | — | PK, FK → palabra_clave | No | — | — | Palabra clave |
| actuacion | credit_id | CHAR | 24 | PK | No | — | — | Id del crédito en TMDB (siempre 24 caracteres) |
| actuacion | pelicula_id | INT | — | FK → pelicula | No | — | ON DELETE CASCADE | Película |
| actuacion | persona_id | INT | — | FK → persona | No | — | — | Actor o actriz |
| actuacion | cast_id | SMALLINT | — | — | No | — | — | Número del crédito dentro de la película (0 a 1 072) |
| actuacion | character_name | VARCHAR | 300 | — | Sí | NULL | — | Personaje (`character` en el dataset; máx. 185). 1 618 vienen vacíos |
| actuacion | cast_order | SMALLINT | — | — | No | — | — | Orden en los créditos (`order` en el dataset; 0 a 73) |
| trabajo | credit_id | CHAR | 24 | PK | No | — | — | Id del crédito en TMDB |
| trabajo | pelicula_id | INT | — | FK → pelicula | No | — | ON DELETE CASCADE | Película |
| trabajo | persona_id | INT | — | FK → persona | No | — | — | Persona del equipo técnico |
| trabajo | department | VARCHAR | 30 | — | No | — | — | Departamento (12 distintos; máx. 17) |
| trabajo | job | VARCHAR | 80 | — | No | — | — | Cargo (384 distintos; máx. 38) |
| calificacion | pelicula_id | INT | — | PK, FK → pelicula | No | — | ON DELETE CASCADE | Película calificada |
| calificacion | user_id | INT | — | PK, FK → usuario | No | — | ON DELETE CASCADE | Usuario que califica |
| calificacion | rating | DECIMAL | 2,1 | — | No | — | CHECK (0.5 a 5.0) | Calificación (de 0,5 en 0,5) |
| calificacion | timestamp | INT UNSIGNED | — | — | No | — | — | Fecha y hora en segundos desde 1970 (UTC), como en el dataset; `FROM_UNIXTIME` la muestra como fecha |

Las restricciones `CHECK` repiten las reglas de la limpieza (PFR-01): lo que la limpieza dejó en NULL, como el presupuesto en 0, no puede volver a entrar con otro valor. Las claves foráneas hacia pelicula y usuario usan `ON DELETE CASCADE` (si se borra la película, se borran sus géneros, créditos y calificaciones). Las que apuntan a un catálogo usan `RESTRICT` (no se puede borrar un género que todavía tiene películas).

### Tabla 19. Índices definidos

Además de la clave primaria de cada tabla (índice `PRIMARY`):

| Índice | Tabla | Columna(s) | Justificación |
|---|---|---|---|
| uq_pelicula_imdb_id | pelicula | imdb_id | Clave alterna: evita dos películas con el mismo id de IMDb y sirve para buscar por ese id |
| uq_genero_name | genero | name | Clave alterna: no puede haber dos géneros con el mismo nombre |
| uq_pais_name | pais | name | Clave alterna: no puede haber dos países con el mismo nombre |
| idx_pelicula_coleccion | pelicula | coleccion_id | Clave foránea; películas de una saga |
| idx_pelicula_original_language | pelicula | original_language | Clave foránea; películas por idioma original |
| idx_pelicula_title | pelicula | title | Búsqueda por título (`WHERE title LIKE 'Star%'`) |
| idx_pelicula_release_date | pelicula | release_date | Filtros por año o rango de fechas y orden por fecha de estreno |
| idx_pelicula_genero_genero | pelicula_genero | genero_id | Clave foránea; películas de un género (la PK empieza por pelicula_id y no sirve para esta búsqueda) |
| idx_pelicula_compania_compania | pelicula_compania | compania_id | Clave foránea; películas de una compañía |
| idx_pelicula_pais_pais | pelicula_pais | iso_3166_1 | Clave foránea; películas de un país |
| idx_pelicula_idioma_idioma | pelicula_idioma | iso_639_1 | Clave foránea; películas en un idioma |
| idx_pelicula_palabra_clave_palabra | pelicula_palabra_clave | palabra_clave_id | Clave foránea; películas con una palabra clave |
| idx_persona_name | persona | name | Búsqueda de personas por nombre |
| idx_actuacion_pelicula | actuacion | pelicula_id | Clave foránea; reparto de una película |
| idx_actuacion_persona | actuacion | persona_id | Clave foránea; películas en las que actuó una persona |
| idx_trabajo_pelicula | trabajo | pelicula_id | Clave foránea; equipo técnico de una película |
| idx_trabajo_persona | trabajo | persona_id | Clave foránea; trabajos de una persona |
| idx_trabajo_job | trabajo | job | Filtrar por cargo, por ejemplo `job = 'Director'` |
| idx_calificacion_usuario | calificacion | user_id | Clave foránea; calificaciones de un usuario (la PK empieza por pelicula_id) |

La clave de calificacion es (pelicula_id, user_id) y no al revés: lo más común es consultar por película (promedio y número de calificaciones) y el CSV viene película por película, así que la carga inserta en el orden de la clave.

| Archivo DDL | Enlace |
|---|---|
| `sql/01_crear_base.sql` | <https://github.com/pardo2005mp/proyecto-integrador-pfr_bd/blob/proyecto-completo/sql/01_crear_base.sql> |

La ejecución del script, la carga y la verificación están en [`sql/README.md`](../../sql/README.md).
