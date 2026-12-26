# Proyecto Integrador — Procesamiento de datos cinematográficos

![Scala](https://img.shields.io/badge/Scala-3.3.7-DC322F?logo=scala&logoColor=white)
![sbt](https://img.shields.io/badge/sbt-1.11.7-380D09)
![Circe](https://img.shields.io/badge/Circe-0.14.6-5A2D82)
![kantan.csv](https://img.shields.io/badge/kantan.csv-0.8.0-2E7D32)
![JDK](https://img.shields.io/badge/JDK-17%2B-ED8B00?logo=openjdk&logoColor=white)

**Universidad Técnica Particular de Loja (UTPL)** · Prácticum 1.1
Fundamentos de Base de Datos · Programación Funcional y Reactiva

---

## 1. Proyecto

Programa de consola en **Scala 3** que limpia y valida los datos de `pi_movies_complete.csv`, un dataset de películas de TMDB con presupuesto, ingresos, fechas, géneros, idiomas, colecciones, reparto y valoraciones. En los siguientes avances los datos depurados se cargarán y consultarán en una base de datos.

En el **Avance 1** se aplican reglas de limpieza y validación, escritas como funciones puras, sobre una colección de películas reales, y se muestra cuántos registros son válidos e inválidos en cada regla.

| Avance 1 en números | |
|---|---|
| Reglas de limpieza y validación | 13 (3 sobre columnas JSON) |
| Manejo de errores | `Option`, `Either` y `Try` |
| Colección de prueba | 19 películas reales del dataset |
| Comprobaciones automáticas | 57 correctas de 57 |

En el **Avance 2** el programa lee el dataset completo con kantan.csv, arma cada película como `case class Pelicula` (con `Option`, `LocalDate` y números), convierte las columnas JSON con circe, aplica las reglas del Avance 1 a todas las filas y muestra un resumen de ejecución con la tabla de motivos.

| Avance 2 en números (`pi_movies_complete.csv`) | |
|---|---|
| Filas leídas | 3 497 |
| Filas rotas (apartadas) | 17 (pedazos de 7 películas partidas por saltos de línea) |
| Duplicados (mismo id) | 78 |
| Descartados | 0 |
| Corregidos | 2 858 |
| Válidos finales | 3 402 (544 sin cambios + 2 858 corregidos) |
| Reglas aplicadas | 14 (las 13 del Avance 1 + `validarPaises`) |
| Tiempo de ejecución | unos 5 segundos |
| Comprobaciones automáticas | 29 correctas de 29 (más las 57 del Avance 1) |

## 2. Integrantes

| Integrante | Usuario de GitHub | Rol |
|---|---|---|
| Mateo Pardo | [pardo2005mp](https://github.com/pardo2005mp) | Coordinación, repositorio y dataset |
| Josué Ortega Ludeña | [Josue986](https://github.com/Josue986) | Reglas de limpieza y validación |
| Francisco Torres Gallego | [franciscoTG](https://github.com/franciscoTG) | Pruebas y documentación |

## 3. Estructura del repositorio

```text
proyecto-integrador-pfr_bd/
├── data/
│   ├── muestra.csv            # Encabezado + las 19 filas reales de la colección de prueba
│   └── pi_movies_complete.csv # Dataset completo: se copia aquí, pero NO se sube (.gitignore)
├── documentacion/
│   ├── avance1.md             # Documentación del Avance 1 (PFR-01 y PFR-02)
│   ├── avance2.md             # Documentación del Avance 2 (PFR-03)
│   └── img/                   # Capturas de la documentación
├── project/
│   └── build.properties       # Versión de sbt
├── src/main/scala/
│   ├── models/                # case class: Pelicula, PeliculaCruda, Genero, Idioma, Pais, Coleccion y resultados
│   ├── utils/                 # Reglas del Avance 1: Validaciones y LimpiezaJson (circe)
│   ├── lectura/               # LectorCsv (kantan.csv) y ConversorPelicula (fila del CSV -> Pelicula)
│   ├── controllers/           # LimpiezaController (Avance 2) y PeliculaController (Avance 1)
│   ├── views/                 # ConsolaView: resumen, tabla de motivos y reportes en consola
│   ├── pruebas/               # PruebasLimpieza, PruebasReglas, ReporteColeccion y DatosPrueba
│   └── Main.scala             # Lee, limpia y muestra el resumen de ejecución
├── .gitignore                 # Excluye el dataset completo y los archivos de compilación
├── build.sbt
└── README.md
```

Arquitectura MVC adaptada a consola (Avance 2):

```mermaid
flowchart LR
    CSV["data/pi_movies_complete.csv"] --> L["lectura/LectorCsv<br/>kantan.csv"]
    M["Main"] --> C["LimpiezaController"]
    L -->|"filas completas y rotas"| C
    C --> P["lectura/ConversorPelicula"]
    P --> U["utils<br/>Validaciones · LimpiezaJson"]
    U --> P
    P -->|"Either[Descarte, PeliculaLimpia]"| C
    C --> R["ResultadoLimpieza"]
    R --> V["ConsolaView"]
```

## 4. Cómo ejecutar

**Requisitos:** JDK 17 o superior (probado con Temurin 21) y sbt. Scala 3.3.7, sbt 1.11.7, Circe 0.14.6 y kantan.csv 0.8.0 se descargan solos al compilar.

**Antes de ejecutar:** el dataset completo `pi_movies_complete.csv` (~472 MB) **no se sube al repositorio** (está en `.gitignore`). Hay que copiarlo en `data/pi_movies_complete.csv`. En el repositorio solo está `data/muestra.csv`.

```bash
sbt compile                               # compilar
sbt run                                   # Avance 2: lee, limpia y muestra el resumen de data/pi_movies_complete.csv
sbt "run data/muestra.csv"                # lo mismo con otro archivo (por ejemplo data/pi_movies_small.csv)
sbt "runMain pruebas.PruebasLimpieza"     # pruebas del Avance 2 (lectura, conversión y resumen)
sbt "runMain pruebas.PruebasReglas"       # pruebas de cada regla del Avance 1
sbt "runMain pruebas.ReporteColeccion"    # reporte del Avance 1 sobre la colección de prueba
```

En IntelliJ: **File → Open →** seleccionar `build.sbt` **→ Open as Project** (proyecto sbt).

El programa lee el archivo fila por fila, así que no necesita opciones de memoria especiales; con el archivo completo tarda unos 5 segundos. Si el archivo no está en `data/`, muestra un mensaje de error en vez de fallar.

## 5. Documentación por avance

| Avance | Entregas | Documento |
|---|---|---|
| Avance 1 | PFR-01 y PFR-02 | [documentacion/avance1.md](documentacion/avance1.md) |
| Avance 2 | PFR-03 | [documentacion/avance2.md](documentacion/avance2.md) |

## 6. Uso de IA generativa

| Herramienta | Tarea | Qué revisó o corrigió el equipo                                                                                                                                                                                                                                                                                                                                                |
|---|---|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ChatGPT | Interpretación de la rúbrica, propuesta inicial de arquitectura MVC de consola y apoyo en la redacción. | Contrastó la propuesta con la rúbrica y la guía del avance y eligió la arquitectura MVC de consola.                                                                                                                                                                                                                                                                            |
| Claude Code | Exploración del dataset con scripts auxiliares, el controlador, la vista y las pruebas; borrador de `avance1.md`; retiro del dataset completo del repositorio y enlaces permanentes al código | Fijó las condiciones del trabajo (no adelantar entregables, no agregar capas ni dependencias, no modificar el contenido del dataset); pidió que la estructura se pueda reutilizar para cargar los datos depurados en la base de datos de los siguientes avances; realizó comentarios; revisó los errores en IntelliJ; ajustó la tabla de integrantes; hizo los commits y el push. |
| Claude Code | **Avance 2:** prueba de kantan.csv con Scala 3; lector del CSV, `case class Pelicula`, conversión con las reglas del Avance 1, resumen y tabla de motivos; `PruebasLimpieza`; revisión del código con varios agentes (cifras recalculadas aparte con Python, rúbrica y robustez) y arreglo de los fallos que encontró; borrador de `avance2.md` y de los cambios de este README | Dio el enunciado, la rúbrica y la documentación de kantan.csv y circe; pidió cumplir la rúbrica punto por punto; decidió entregar el avance en `main` y dejar el resto del proyecto en otra rama; hizo los commits y el push. |

