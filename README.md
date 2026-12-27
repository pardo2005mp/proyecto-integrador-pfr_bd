# Proyecto Integrador — Procesamiento de datos cinematográficos

![Scala](https://img.shields.io/badge/Scala-3.3.7-DC322F?logo=scala&logoColor=white)
![sbt](https://img.shields.io/badge/sbt-1.11.7-380D09)
![Circe](https://img.shields.io/badge/Circe-0.14.6-5A2D82)
![kantan.csv](https://img.shields.io/badge/kantan.csv-0.8.0-2E7D32)
![doobie](https://img.shields.io/badge/doobie-1.0.0--RC12-4B8BBE)
![HikariCP](https://img.shields.io/badge/HikariCP-pool-6A1B9A)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white)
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

### Proyecto completo (rama `proyecto-completo`)

En esta rama el proyecto llega hasta la base de datos: el programa limpia el dataset, escribe **un CSV por tabla** del modelo lógico (`data/salida/`) y los **carga en MySQL** con un pool de conexiones (doobie + HikariCP), una tabla tras otra y sin hilos. Las listas JSON cortadas ya no se pierden enteras: se quedan sus elementos completos. Como ahora también se revisan `cast`, `crew`, `keywords` y `production_companies`, el resumen de limpieza de esta rama da 2 884 películas corregidas y 518 sin cambios (en el Avance 2 eran 2 858 y 544); los válidos finales siguen siendo 3 402.

| Proyecto completo en números | |
|---|---|
| Modelo E/R (BD-05) | 11 entidades y 12 relaciones → [documentacion/modelo_entidad_relacion](documentacion/modelo_entidad_relacion/README.md) |
| Modelo lógico en 3FN (BD-07 a BD-09) | 17 tablas → [documentacion/modelo_logico](documentacion/modelo_logico/README.md) |
| Script de la base (MySQL 8.4) | [sql/01_crear_base.sql](sql/01_crear_base.sql): 17 tablas, 18 claves foráneas, 12 `CHECK` y 19 índices además de las claves primarias |
| CSV limpios | 17 archivos, 5 601 964 filas (5 151 634 son calificaciones) |
| Carga en MySQL | las 17 tablas cuadran: filas del CSV = filas insertadas = filas en la base ([sql/README.md](sql/README.md)) |
| Comprobaciones automáticas | 29 + 21 + 57 correctas (`PruebasLimpieza`, `PruebasExportacion` y `PruebasReglas`) |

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
│   ├── pi_movies_complete.csv # Dataset completo: se copia aquí, pero NO se sube (.gitignore)
│   └── salida/                # CSV limpios, uno por tabla (los genera ExportarCsv; no se suben)
├── documentacion/
│   ├── avance1.md             # Documentación del Avance 1 (PFR-01 y PFR-02)
│   ├── avance2.md             # Documentación del Avance 2 (PFR-03)
│   ├── modelo_entidad_relacion/ # BD-05: modelo E/R (.erdplus editable, imagen y explicación)
│   ├── modelo_logico/         # BD-07 a BD-09: modelo lógico (.drawio editable, imagen, dependencias,
│   │                          #   normalización, diccionario de datos e índices)
│   ├── Informe_Avance1_Practicum_1_1.docx # Informe del Practicum
│   └── img/                   # Capturas de la documentación
├── project/
│   └── build.properties       # Versión de sbt
├── sql/
│   ├── 01_crear_base.sql      # DDL: crea peliculas_db (17 tablas, claves, CHECK e índices)
│   ├── 02_verificar_carga.sql # Consultas de verificación después de la carga (BD-10)
│   └── README.md              # Cómo crear, cargar y verificar la base; resultados de la carga
├── src/main/resources/
│   ├── application.conf       # Datos de la conexión a MySQL (sin la clave)
│   └── credenciales.ejemplo.conf # Plantilla: se copia como credenciales.conf (no se sube)
├── src/main/scala/
│   ├── models/                # case class: Pelicula, PeliculaCruda, Genero, Persona, Actuacion... y resultados
│   ├── utils/                 # Reglas del Avance 1: Validaciones y LimpiezaJson (circe)
│   ├── lectura/               # LectorCsv (kantan.csv) y ConversorPelicula (fila del CSV -> Pelicula)
│   ├── exportacion/           # ExportadorCsv: un CSV por tabla del modelo lógico
│   ├── basedatos/             # Conexion (pool HikariCP con doobie) y CargaBaseDatos (carga por lotes)
│   ├── controllers/           # LimpiezaController, ExportacionController y PeliculaController (Avance 1)
│   ├── views/                 # ConsolaView: resumen, tabla de motivos, exportación y carga
│   ├── pruebas/               # PruebasLimpieza, PruebasExportacion, PruebasReglas, ReporteColeccion y DatosPrueba
│   ├── Main.scala             # Lee, limpia y muestra el resumen de ejecución
│   ├── ExportarCsv.scala      # Limpia y escribe los CSV de data/salida/
│   └── CargarBaseDatos.scala  # Carga los CSV en MySQL
├── .gitignore                 # Excluye el dataset completo, data/salida/, credenciales y archivos de compilación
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

Proyecto completo: del dataset limpio a MySQL.

```mermaid
flowchart LR
    E["ExportarCsv"] --> EC["ExportacionController"]
    EC --> LC["LimpiezaController<br/>(Avance 2)"]
    EC --> X["exportacion/ExportadorCsv<br/>kantan.csv"]
    X --> S["data/salida/<br/>17 CSV"]
    S --> CB["basedatos/CargaBaseDatos<br/>doobie, por lotes"]
    K["CargarBaseDatos"] --> CB
    CB --> P["basedatos/Conexion<br/>pool HikariCP"]
    P --> DB[("MySQL 8.4<br/>peliculas_db")]
    SQL["sql/01_crear_base.sql"] --> DB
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

**Proyecto completo** (MySQL 8.4; el paso a paso con capturas del resultado está en [sql/README.md](sql/README.md)):

```bash
mysql -u root -p -e "source sql/01_crear_base.sql"   # 1. crea la base peliculas_db vacía (o abrir el script en Workbench)
sbt "runMain ExportarCsv"                  # 2. limpia y escribe los 17 CSV en data/salida/
#                                            3. copiar src/main/resources/credenciales.ejemplo.conf como credenciales.conf
#                                               y poner el usuario y la clave de MySQL
sbt "runMain CargarBaseDatos"              # 4. carga los CSV con el pool de conexiones
mysql -u root -p --table -e "source sql/02_verificar_carga.sql"  # 5. verifica conteos e integridad
sbt "runMain pruebas.PruebasExportacion"   # pruebas de las columnas JSON nuevas y de los CSV
```

En IntelliJ: **File → Open →** seleccionar `build.sbt` **→ Open as Project** (proyecto sbt).

El programa lee el archivo fila por fila, así que no necesita opciones de memoria especiales; con el archivo completo tarda unos 5 segundos. Si el archivo no está en `data/`, muestra un mensaje de error en vez de fallar.

## 5. Documentación por avance

| Avance | Entregas | Documento |
|---|---|---|
| Avance 1 | PFR-01 y PFR-02 | [documentacion/avance1.md](documentacion/avance1.md) |
| Avance 2 | PFR-03 | [documentacion/avance2.md](documentacion/avance2.md) |
| Modelo E/R | BD-05 | [documentacion/modelo_entidad_relacion](documentacion/modelo_entidad_relacion/README.md) |
| Modelo lógico, dependencias, normalización y diseño físico | BD-07, BD-08 y BD-09 | [documentacion/modelo_logico](documentacion/modelo_logico/README.md) |
| Base de datos creada, cargada y verificada | BD-09 y BD-10 | [sql/README.md](sql/README.md) |

## 6. Uso de IA generativa

| Herramienta | Tarea | Qué revisó o corrigió el equipo                                                                                                                                                                                                                                                                                                                                                |
|---|---|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ChatGPT | Interpretación de la rúbrica, propuesta inicial de arquitectura MVC de consola y apoyo en la redacción. | Contrastó la propuesta con la rúbrica y la guía del avance y eligió la arquitectura MVC de consola.                                                                                                                                                                                                                                                                            |
| Claude Code | Exploración del dataset con scripts auxiliares, el controlador, la vista y las pruebas; borrador de `avance1.md`; retiro del dataset completo del repositorio y enlaces permanentes al código | Fijó las condiciones del trabajo (no adelantar entregables, no agregar capas ni dependencias, no modificar el contenido del dataset); pidió que la estructura se pueda reutilizar para cargar los datos depurados en la base de datos de los siguientes avances; realizó comentarios; revisó los errores en IntelliJ; ajustó la tabla de integrantes; hizo los commits y el push. |
| Claude Code | **Avance 2:** prueba de kantan.csv con Scala 3; lector del CSV, `case class Pelicula`, conversión con las reglas del Avance 1, resumen y tabla de motivos; `PruebasLimpieza`; revisión del código con varios agentes (cifras recalculadas aparte con Python, rúbrica y robustez) y arreglo de los fallos que encontró; borrador de `avance2.md` y de los cambios de este README | Dio el enunciado, la rúbrica y la documentación de kantan.csv y circe; pidió cumplir la rúbrica punto por punto; decidió entregar el avance en `main` y dejar el resto del proyecto en otra rama; hizo los commits y el push. |
| Claude Code | **Proyecto completo (rama `proyecto-completo`):** lectura de `cast`, `crew`, `keywords` y `production_companies` y recuperación de los elementos completos de las listas cortadas; exportación a un CSV por tabla; conexión con pool (doobie + HikariCP) y carga por lotes; modelo lógico, diagrama, `sql/01_crear_base.sql` y `sql/02_verificar_carga.sql`; `PruebasExportacion`; prueba de la carga, la verificación y el respaldo en un MySQL 8.4 local; borrador de la documentación de BD-05 a BD-10 | Pidió terminar el proyecto en la rama `proyecto-completo`: conexión con pool usando doobie (lo mismo que usó su compañero), carga sin hilos, los resultados ya limpios en CSV, una carpeta para el modelo E/R, otra para el modelo lógico y el script de la base; hizo los commits y el push. |

