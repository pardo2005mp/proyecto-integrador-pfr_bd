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
| Script SQL de carga (PFR-05) | `GenerarScriptSql` escribe 5 611 `INSERT` de 1 000 filas; MySQL lo ejecuta sin errores en 136 s |
| Análisis descriptivo (PFR-04) | `AnalizarDatos`: estadísticas de 6 columnas antes y después de la limpieza, frecuencias y atípicos |
| Consultas (BD-11 y PFR-06) | 10 consultas SQL en [sql/03_consultas.sql](sql/03_consultas.sql) y 7 desde Scala con doobie (`ExplotarDatos`) |
| Prueba NoSQL (BD-11) | `PruebaNoSql` guarda las 3 402 películas como documentos en MongoDB y hace 2 consultas y 1 agregación |
| Comprobaciones automáticas | 29 + 22 + 57 + 14 correctas (`PruebasLimpieza`, `PruebasExportacion`, `PruebasReglas` y `PruebasAnalisis`) |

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
│   ├── Informe_Avance1_Practicum_1_1.pdf  # El mismo informe en PDF
│   └── img/                   # Capturas de la documentación
├── project/
│   └── build.properties       # Versión de sbt
├── sql/
│   ├── 01_crear_base.sql      # DDL: crea peliculas_db (17 tablas, claves, CHECK e índices)
│   ├── 02_verificar_carga.sql # Consultas de verificación después de la carga (BD-10)
│   ├── 03_consultas.sql       # Las 10 consultas de explotación (BD-11)
│   └── README.md              # Cómo crear, cargar y verificar la base; resultados de la carga
├── src/main/resources/
│   ├── application.conf       # Datos de la conexión a MySQL (sin la clave)
│   └── credenciales.ejemplo.conf # Plantilla: se copia como credenciales.conf (no se sube)
├── src/main/scala/
│   ├── models/                # case class: Pelicula, PeliculaCruda, Genero, Persona, Actuacion... y resultados
│   ├── utils/                 # Reglas del Avance 1: Validaciones y LimpiezaJson (circe)
│   ├── lectura/               # LectorCsv (kantan.csv) y ConversorPelicula (fila del CSV -> Pelicula)
│   ├── exportacion/           # ExportadorCsv (un CSV por tabla) y GeneradorSql (script de carga, PFR-05)
│   ├── basedatos/             # Conexion (pool HikariCP con doobie), CargaBaseDatos y ConsultasPeliculas (PFR-06)
│   ├── analisis/              # Estadisticas y AnalisisDescriptivo (PFR-04)
│   ├── nosql/                 # PruebaMongo: prueba de concepto en MongoDB (BD-11)
│   ├── controllers/           # LimpiezaController, ExportacionController y PeliculaController (Avance 1)
│   ├── views/                 # ConsolaView: resumen, tabla de motivos, exportación y carga
│   ├── pruebas/               # PruebasLimpieza, PruebasExportacion, PruebasReglas, ReporteColeccion y DatosPrueba
│   ├── Main.scala             # Lee, limpia y muestra el resumen de ejecución
│   ├── ExportarCsv.scala      # Limpia y escribe los CSV de data/salida/
│   ├── CargarBaseDatos.scala  # Carga los CSV en MySQL con el pool de conexiones
│   ├── GenerarScriptSql.scala # Escribe data/salida/carga_peliculas.sql (PFR-05)
│   ├── AnalizarDatos.scala    # Análisis descriptivo, crudo frente a depurado (PFR-04)
│   ├── ExplotarDatos.scala    # Consultas a MySQL desde Scala (PFR-06)
│   └── PruebaNoSql.scala      # Pasa las películas a MongoDB y las consulta (BD-11)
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

**Para la base de datos:** MySQL 8.4 encendido y el archivo `src/main/resources/credenciales.conf` (copia de `credenciales.ejemplo.conf` con el usuario y la clave de MySQL; no se sube a GitHub). Para la prueba NoSQL, MongoDB en el puerto 27017.

**Forma fácil: ejecutar `Main`.** En IntelliJ se abre `src/main/scala/Main.scala` y se pulsa Run (o `sbt run` en una consola). Aparece este menú:

```text
  1. Ejecutar todo en orden (pasos 2 a 9, unos 5 minutos)
  2. Leer y limpiar el dataset (PFR-03)
  3. Análisis descriptivo, crudo frente a depurado (PFR-04)
  4. Exportar los datos limpios a CSV, uno por tabla
  5. Generar el script SQL de carga (PFR-05)
  6. Crear la base peliculas_db en MySQL (BD-09)
  7. Cargar los CSV en MySQL con el pool de conexiones (BD-10)
  8. Consultas desde Scala (PFR-06)
  9. Prueba de concepto en MongoDB (BD-11)
 10. Pruebas del programa
  0. Salir
```

La opción 1 hace todo: limpia, analiza, exporta los CSV, genera el script SQL, crea la base (si ya existe la borra y la crea vacía, por eso pregunta antes), la carga, ejecuta las consultas y la prueba en MongoDB. Si un paso falla, se detiene y muestra cuál fue. Con `sbt "run data/muestra.csv"` el menú usa otro dataset.

**Cada parte por separado** (lo mismo que el menú, con sbt):

```bash
sbt compile                               # compilar
sbt "runMain pruebas.PruebasLimpieza"     # pruebas del Avance 2 (lectura, conversión y resumen)
sbt "runMain pruebas.PruebasReglas"       # pruebas de cada regla del Avance 1
sbt "runMain pruebas.ReporteColeccion"    # reporte del Avance 1 sobre la colección de prueba
```

**Proyecto completo** (MySQL 8.4; el paso a paso con capturas del resultado está en [sql/README.md](sql/README.md)):

```bash
sbt "runMain CrearBaseDatos"               # 1. crea la base peliculas_db vacía con sql/01_crear_base.sql
#                                               (o: mysql -u root -p -e "source sql/01_crear_base.sql", o Workbench)
sbt "runMain ExportarCsv"                  # 2. limpia y escribe los 17 CSV en data/salida/
#                                            3. copiar src/main/resources/credenciales.ejemplo.conf como credenciales.conf
#                                               y poner el usuario y la clave de MySQL
sbt "runMain CargarBaseDatos"              # 4. carga los CSV con el pool de conexiones
mysql -u root -p --table -e "source sql/02_verificar_carga.sql"  # 5. verifica conteos e integridad
sbt "runMain pruebas.PruebasExportacion"   # pruebas de las columnas JSON nuevas y de los CSV
sbt "runMain GenerarScriptSql"             # PFR-05: script SQL de carga en data/salida/carga_peliculas.sql
sbt "runMain AnalizarDatos"                # PFR-04: análisis descriptivo
sbt "runMain ExplotarDatos"                # PFR-06: consultas desde Scala (con la base cargada)
sbt "runMain PruebaNoSql"                  # BD-11: prueba en MongoDB (servidor local en el puerto 27017)
sbt "runMain pruebas.PruebasAnalisis"      # pruebas de la estadística y del texto del script SQL
```

El script SQL generado es otra forma de cargar la base: `mysql -u root -p < data/salida/carga_peliculas.sql` (en PowerShell, `cmd /c "mysql -u root -p < data\salida\carga_peliculas.sql"`).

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

El desarrollo del proyecto combina programación, decisiones de diseño y aportes técnicos humanos con asistencia de herramientas de IA. Su uso se registra para distinguir las tareas de apoyo de la participación humana en cada etapa.

| Herramienta | Tarea de apoyo | Aporte humano y revisión del equipo |
|---|---|---|
| ChatGPT | Interpretación de la rúbrica, orientación sobre MVC de consola y apoyo en la redacción. | Análisis de los requisitos y elección de la arquitectura MVC adaptada al proyecto. |
| Claude Code — Avance 1 | Apoyo en la exploración del dataset, programación y revisión del controlador, la vista y las pruebas; asistencia con la documentación y los enlaces al código. | Definición del alcance, las reglas de limpieza y la estructura reutilizable del proyecto; revisión de errores en IntelliJ, resultados y documentación. |
| Claude Code — Avance 2 | Asistencia en la programación y revisión del lector CSV con kantan.csv, las conversiones, las pruebas y el resumen de limpieza; apoyo en la depuración y documentación. | Selección de librerías, definición de los criterios de procesamiento y revisión de los resultados. Se decidió mantener el avance en la rama `main` y continuar el desarrollo completo en otra rama. |
| Claude Code — Proyecto completo | Asistencia en el tratamiento de columnas JSON, recuperación de listas truncadas, programación y revisión de componentes, integración, depuración y pruebas; colaboración en el modelo lógico, scripts SQL y documentación técnica. | Aportes técnicos humanos en el diseño y la codificación de la conexión a MySQL, el pool de conexiones con Doobie y HikariCP y la exportación de datos limpios a CSV por tabla. Definición de la estrategia de carga secuencial por lotes y de la estructura del proyecto, integración con la base de datos y revisión de los resultados. |

