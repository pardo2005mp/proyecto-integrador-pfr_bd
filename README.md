# Proyecto Integrador — Procesamiento de datos cinematográficos

![Scala](https://img.shields.io/badge/Scala-3.3.7-DC322F?logo=scala&logoColor=white)
![sbt](https://img.shields.io/badge/sbt-1.11.7-380D09)
![Circe](https://img.shields.io/badge/Circe-0.14.6-5A2D82)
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
│   └── muestra.csv            # Encabezado + las 19 filas reales de la colección de prueba
├── documentacion/
│   └── avance1.md             # Documentación del Avance 1 (PFR-01 y PFR-02)
├── project/
│   └── build.properties       # Versión de sbt
├── src/main/scala/
│   ├── models/                # case class: registro crudo, elementos JSON, reglas y resultados
│   ├── utils/                 # Reglas puras: Validaciones y LimpiezaJson
│   ├── controllers/           # PeliculaController: aplica las reglas y cuenta resultados
│   ├── views/                 # ConsolaView: muestra los resultados en consola
│   ├── pruebas/               # DatosPrueba (colección) y PruebasReglas (pruebas)
│   └── Main.scala             # Punto de entrada
├── .gitignore                 # Excluye el dataset completo y los archivos de compilación
├── build.sbt
└── README.md
```

Arquitectura MVC adaptada a consola:

```mermaid
flowchart LR
    D["DatosPrueba<br/>19 películas reales"] --> M["Main"]
    M --> C["PeliculaController"]
    C --> U["utils<br/>Validaciones · LimpiezaJson"]
    U --> C
    C --> R["ResumenValidacion"]
    R --> V["ConsolaView"]
```

## 4. Cómo ejecutar

**Requisitos:** JDK 17 o superior (probado con Temurin 21) y sbt. Scala 3.3.7, sbt 1.11.7 y Circe 0.14.6 se descargan solos al compilar.

```bash
sbt compile                            # compilar
sbt run                                # resultados por regla sobre la colección de prueba
sbt "runMain pruebas.PruebasReglas"    # pruebas de cada regla (entrada válida e inválida)
```

En IntelliJ: **File → Open →** seleccionar `build.sbt` **→ Open as Project** (proyecto sbt).

El dataset completo `pi_movies_complete.csv` (~472 MB) **no se sube al repositorio**: está excluido en `.gitignore`. Quien necesite trabajar con él lo copia en `data/pi_movies_complete.csv`. En el repositorio solo está `data/muestra.csv`.

> El Avance 1 no lee el CSV completo: trabaja con la colección de `DatosPrueba.scala`, copiada de `data/muestra.csv`. La lectura del dataset completo corresponde al Avance 2 (PFR-03).

## 5. Documentación por avance

| Avance | Entregas | Documento |
|---|---|---|
| Avance 1 | PFR-01 y PFR-02 | [documentacion/avance1.md](documentacion/avance1.md) |

## 6. Uso de IA generativa

| Herramienta | Tarea | Qué revisó o corrigió el equipo                                                                                                                                                                                                                                                                                                                                                |
|---|---|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ChatGPT | Interpretación de la rúbrica, propuesta inicial de arquitectura MVC de consola y apoyo en la redacción. | Contrastó la propuesta con la rúbrica y la guía del avance y eligió la arquitectura MVC de consola.                                                                                                                                                                                                                                                                            |
| Claude Code | Exploración del dataset con scripts auxiliares, el controlador, la vista y las pruebas; borrador de `avance1.md`; retiro del dataset completo del repositorio y enlaces permanentes al código | Fijó las condiciones del trabajo (no adelantar entregables, no agregar capas ni dependencias, no modificar el contenido del dataset); pidió que la estructura se pueda reutilizar para cargar los datos depurados en la base de datos de los siguientes avances; realizó comentarios; revisó los errores en IntelliJ; ajustó la tabla de integrantes; hizo los commits y el push. |

