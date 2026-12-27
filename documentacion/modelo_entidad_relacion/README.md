# Modelo entidad-relación (BD-05)

Modelo conceptual del dataset de películas. Se hizo en [ERDPlus](https://erdplus.com) con notación de Chen y marcas de cardinalidad mínima y máxima.

| Archivo | Para qué |
|---|---|
| [`modelo_conceptual.erdplus`](modelo_conceptual.erdplus) | Archivo editable: en ERDPlus, *Open* y se elige este archivo |
| [`modelo_conceptual.png`](modelo_conceptual.png) | Imagen en alta resolución (la misma del informe del Practicum) |

![Modelo entidad-relación](modelo_conceptual.png)

Junto a cada entidad, el círculo indica mínimo 0 (participación parcial) y la raya, mínimo 1 (participación total). La pata de gallo indica máximo N y la raya, máximo 1. El subrayado marca el identificador y (O), los atributos opcionales.

## Entidades (11)

| Entidad | Identificador | Atributos | Sale de la columna |
|---|---|---|---|
| Pelicula | `id` | imdb_id (O), title, original_title, overview (O), tagline (O), homepage (O), poster_path (O), release_date (O), runtime (O), budget (O), revenue (O), popularity, vote_average (O), vote_count, status (O), adult, video | columnas simples |
| Coleccion | `id` | name, poster_path (O), backdrop_path (O) | `belongs_to_collection` |
| Genero | `id` | name | `genres` |
| Compania | `id` | name | `production_companies` |
| Pais | `iso_3166_1` | name | `production_countries` |
| Idioma | `iso_639_1` | name (O) | `spoken_languages` y `original_language` |
| PalabraClave | `id` | name | `keywords` |
| Persona | `id` | name, gender, profile_path (O) | `cast` y `crew` |
| Actuacion | `credit_id` | cast_id, character (O), order | `cast` |
| Trabajo | `credit_id` | job, department | `crew` |
| Usuario | `userId` | (solo el identificador) | `ratings` |

## Relaciones (12)

| Relación | Entidades | Tipo | Participación | Por qué (datos del dataset limpio) |
|---|---|---|---|---|
| Califica | Usuario – Pelicula | M:N, con `rating` y `timestamp` | Usuario: total. Pelicula: parcial | 5 151 634 calificaciones de 253 427 usuarios; ningún usuario califica dos veces la misma película. Un usuario solo existe si calificó. En el archivo todas las películas tienen calificaciones, pero una película se puede registrar sin ellas. |
| Pertenece | Pelicula – Coleccion | N:1 | Pelicula: parcial. Coleccion: total | 3 010 películas no tienen saga y ninguna tiene más de una. Las 281 colecciones aparecen en al menos una película; 217 en una sola. |
| TieneGenero | Pelicula – Genero | M:N | Pelicula: parcial. Genero: total | Hasta 5 géneros por película; 301 tienen la lista vacía. Los 20 géneros aparecen en alguna película. |
| Produce | Compania – Pelicula | M:N | Compania: total. Pelicula: parcial | 3 352 compañías; hasta 22 por película; 838 películas sin compañías. |
| ProducidaEn | Pelicula – Pais | M:N | Pelicula: parcial. Pais: total | 94 países; hasta 4 por película; 498 películas sin países. |
| Habla | Pelicula – Idioma | M:N | Pelicula: parcial. Idioma: parcial | Hasta 4 idiomas por película y 326 películas sin idiomas. `ab` solo aparece como idioma original, así que hay idiomas que ninguna película habla. |
| IdiomaOriginal | Pelicula – Idioma | N:1 | Pelicula: parcial. Idioma: parcial | `original_language` guarda un solo código por película (51 códigos distintos) y falta en 1 película. 36 idiomas hablados no son el original de ninguna. |
| Describe | PalabraClave – Pelicula | M:N | PalabraClave: total. Pelicula: parcial | 5 702 palabras clave; hasta 42 por película; 974 películas sin palabras clave. |
| TieneReparto | Pelicula – Actuacion | 1:N | Pelicula: parcial. Actuacion: total | Cada actuación (`credit_id`) es de una sola película; 170 películas tienen el reparto vacío. |
| Interpreta | Persona – Actuacion | 1:N | Persona: parcial. Actuacion: total | 45 727 actuaciones. En 76 películas una persona hace más de un personaje: por eso la actuación es una entidad con su propio identificador y no una relación M:N. |
| TieneEquipo | Pelicula – Trabajo | 1:N | Pelicula: parcial. Trabajo: total | Cada trabajo (`credit_id`) es de una sola película; 42 películas no tienen equipo técnico. |
| Desempena | Persona – Trabajo | 1:N | Persona: parcial. Trabajo: total | 43 467 trabajos. En 1 977 películas una persona tiene más de un cargo, pero nunca repite el mismo. |

## Decisiones del modelo

1. El modelo se basa en las 3 402 películas únicas del archivo: las 78 filas que repiten un id son duplicados y las 17 filas partidas por saltos de línea no se cuentan.
2. Coleccion, Genero, Compania, Pais y PalabraClave solo se registran si aparecen en alguna película; por eso su participación es total. Idioma es la excepción: puede figurar solo como idioma hablado o solo como idioma original.
3. Cada crédito del reparto y del equipo técnico se identifica por `credit_id` (89 194 valores, ninguno repetido), porque una persona puede tener varios créditos en la misma película.
4. Toda persona tiene al menos una actuación o un trabajo (31 194 solo actúan, 27 263 solo están en el equipo técnico y 1 185 en los dos). El E/R no puede expresar «al menos una de las dos relaciones», así que queda como regla de negocio.
5. `vote_average` y `vote_count` son los valores que trae el dataset; no se calculan desde `ratings`, que usa otra escala (0,5 a 5 frente a 0 a 10). Por eso no son atributos derivados.
6. El 0 en `budget`, `revenue` y `runtime`, y el 0 de `vote_average` sin votos, se tratan como dato faltante (reglas de PFR-01); por eso esos atributos son opcionales (O).
7. `imdb_id` no se repite, pero falta en una película: queda como atributo opcional y no como identificador.
8. `job` y `department` van en Trabajo: 5 de los 384 cargos aparecen en más de un departamento (por ejemplo, *Sound Recordist* en Crew y en Sound), así que el cargo no determina el departamento.

> Las cifras son las del dataset ya limpio, el mismo que se carga en la base: las listas JSON cortadas conservan sus elementos completos (ver [modelo lógico](../modelo_logico/README.md)). El paso al modelo relacional está en [`../modelo_logico/`](../modelo_logico/README.md).
