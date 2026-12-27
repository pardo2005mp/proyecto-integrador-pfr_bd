# Base de datos MySQL (BD-09 y BD-10)

Scripts de la base `peliculas_db` (MySQL 8.4) y resultado de cargar en ella los datos limpios. El diseño (modelo lógico, dependencias, normalización, diccionario de datos e índices) está en [`documentacion/modelo_logico`](../documentacion/modelo_logico/README.md).

| Archivo | Qué hace |
|---|---|
| [`01_crear_base.sql`](01_crear_base.sql) | DDL. Borra y crea `peliculas_db` con 17 tablas: 17 claves primarias, 18 claves foráneas, 12 `CHECK` y 19 índices (3 `UNIQUE`) |
| [`02_verificar_carga.sql`](02_verificar_carga.sql) | Solo consultas: conteos por tabla, filas huérfanas, reglas de la limpieza, datos faltantes, rangos, restricciones e índices |
| [`03_consultas.sql`](03_consultas.sql) | Las 10 consultas de explotación de BD-11 (filtros, JOIN, GROUP BY con HAVING y subconsultas) |
| `data/salida/carga_peliculas.sql` (no se sube) | Script de carga que genera el programa (PFR-05): 5 611 `INSERT` de 1 000 filas en una transacción |

## 1. Paso a paso

**Requisitos:** MySQL Server 8.4 y MySQL Workbench, JDK 17 o superior, sbt y el dataset en `data/pi_movies_complete.csv`. Los comandos se escriben en la carpeta del proyecto.

1. **Crear la base.** En Workbench: *File → Open SQL Script…*, elegir `sql/01_crear_base.sql` y ejecutar todo (el rayo). Al final, `SHOW TABLES` muestra las 17 tablas. Por consola:

   ```bash
   mysql -u root -p -e "source sql/01_crear_base.sql"
   ```

   En PowerShell no existe `<`, por eso se usa `source`. Si `mysql` no se reconoce, se pone la ruta completa: `& "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -p -e "source sql/01_crear_base.sql"`.

2. **Generar los CSV limpios** (tarda alrededor de un minuto):

   ```bash
   sbt "runMain ExportarCsv"
   ```

   Escribe 17 archivos en `data/salida/` (unos 150 MB; están en `.gitignore`). Primero muestra el mismo resumen de limpieza del Avance 2 y después las filas de cada archivo.

3. **Poner la clave de MySQL.** Copiar `src/main/resources/credenciales.ejemplo.conf` como `credenciales.conf` en la misma carpeta y escribir el usuario y la clave. Ese archivo no se sube a GitHub. También se puede usar la variable de entorno `MYSQL_CLAVE`; para otro servidor o puerto, `MYSQL_URL`.

4. **Cargar** (unos 4 minutos):

   ```bash
   sbt "runMain CargarBaseDatos"
   ```

   Si la base ya tiene datos, el programa no carga nada y pide volver a ejecutar `01_crear_base.sql` (así no se duplican filas).

   Otra forma de cargar, sin el pool: `sbt "runMain GenerarScriptSql"` escribe `data/salida/carga_peliculas.sql` y MySQL lo ejecuta con `mysql -u root -p < data/salida/carga_peliculas.sql` (en PowerShell, `cmd /c "mysql -u root -p < data\salida\carga_peliculas.sql"`). En la prueba terminó sin errores en 136 s.

5. **Verificar.** Abrir `sql/02_verificar_carga.sql` en Workbench y ejecutarlo, o por consola:

   ```bash
   mysql -u root -p --table -e "source sql/02_verificar_carga.sql"
   ```

## 2. Cómo carga el programa

- `basedatos/Conexion.scala` lee los datos de la conexión de `application.conf` y crea el pool con `HikariTransactor.fromHikariConfig` (doobie-hikari). Es un `Resource`: el pool se cierra solo al terminar, aunque haya un error.
- `basedatos/CargaBaseDatos.scala` recorre las 17 tablas en el orden de las claves foráneas (primero los catálogos, después `pelicula` y al final las tablas que apuntan a ella). De cada CSV lee el encabezado y arma un `INSERT INTO tabla (columnas) VALUES (...), (...), ...` con fragmentos de doobie; una celda vacía va como `NULL`.
- Cada lote (hasta 5 000 filas) es una transacción. Los lotes van uno después de otro, con recursión (sin `while` ni `var`) y **sin hilos**. MySQL acepta como máximo 65 535 valores por sentencia, así que el lote se ajusta al número de columnas (en `pelicula`, que tiene 20 columnas, van de 3 000 en 3 000).
- Al terminar cada tabla cuenta las filas de la base (`SELECT COUNT(*)`) y las compara con el CSV.

## 3. Resultado de la carga

Corrida del 26/12/2026 en MySQL 8.4.6 (Windows 11, JDK 21):

![Carga en MySQL](../documentacion/img/carga_mysql.png)

### Tabla 20. Verificación de la carga por tabla

Los datos depurados son los 17 CSV que escribe `ExportarCsv` (salida completa en [`documentacion/img/exportacion_csv.png`](../documentacion/img/exportacion_csv.png)).

| Tabla | Registros en datos depurados | Registros cargados | Diferencia | Explicación de la diferencia |
|---|---:|---:|---:|---|
| idioma | 87 | 87 | 0 | 86 idiomas de `spoken_languages` + `ab`, que solo aparece como idioma original |
| pais | 94 | 94 | 0 | — |
| genero | 20 | 20 | 0 | — |
| compania | 3 352 | 3 352 | 0 | — |
| palabra_clave | 5 702 | 5 702 | 0 | — |
| coleccion | 281 | 281 | 0 | — |
| persona | 59 642 | 59 642 | 0 | Personas distintas de `cast` y `crew` |
| usuario | 253 427 | 253 427 | 0 | Usuarios distintos de `ratings` |
| pelicula | 3 402 | 3 402 | 0 | Del dataset: 3 497 filas leídas − 17 filas rotas − 78 duplicados = 3 402 |
| pelicula_genero | 6 567 | 6 567 | 0 | — |
| pelicula_compania | 5 693 | 5 693 | 0 | — |
| pelicula_pais | 3 716 | 3 716 | 0 | — |
| pelicula_idioma | 3 982 | 3 982 | 0 | — |
| pelicula_palabra_clave | 15 171 | 15 171 | 0 | — |
| actuacion | 45 727 | 45 727 | 0 | — |
| trabajo | 43 467 | 43 467 | 0 | — |
| calificacion | 5 151 634 | 5 151 634 | 0 | — |
| **Total** | **5 601 964** | **5 601 964** | **0** | |

### Integridad comprobada con consultas (`02_verificar_carga.sql`)

| Comprobación | Resultado |
|---|---|
| Filas por tabla contra lo exportado | las 17 tablas cuadran |
| Filas huérfanas (FK que apunta a algo que no existe), 10 consultas con `LEFT JOIN` | 0 en todas |
| Reglas de la limpieza: budget, revenue o runtime en 0, nota sin votos o fuera de 0–10, imdb_id sin formato, estado desconocido, título vacío | 0 en todas |
| Datos faltantes en pelicula | imdb_id 1, idioma original 1, fecha 6, duración 111, presupuesto 2 560, ingresos 2 609, nota 233, estado 5, colección 3 010 (los mismos que dejó la limpieza) |
| Rangos | estrenos del 1892-01-01 al 2017-11-15; duración de 1 a 877 min; nota de 0,0 a 10,0; calificaciones de 0,5 a 5,0 (promedio 3,479) entre enero de 1995 y agosto de 2017 |
| Restricciones creadas | 17 PRIMARY KEY, 18 FOREIGN KEY, 3 UNIQUE y 12 CHECK |
| Índices creados | 17 `PRIMARY` + 19 más |

Además, estas 8 sentencias con datos sucios **fallan** como deben (se probaron dentro de una transacción que después se deshizo):

| Sentencia de prueba | Error de MySQL |
|---|---|
| Película con `budget = 0` | 3819: Check constraint `ck_pelicula_budget` is violated |
| Película con nota 7,5 y 0 votos | 3819: Check constraint `ck_pelicula_votos` is violated |
| Película con estado `'Post Pro'` (cortado) | 3819: Check constraint `ck_pelicula_status` is violated |
| `pelicula_genero` con un género que no existe | 1452: a foreign key constraint fails (`fk_pelicula_genero_genero`) |
| Calificación de 7,0 | 3819: Check constraint `ck_calificacion_rating` is violated |
| Borrar el género Drama (tiene películas) | 1451: Cannot delete or update a parent row (`fk_pelicula_genero_genero`) |
| Película con un id que ya existe (161) | 1062: Duplicate entry '161' for key 'pelicula.PRIMARY' |
| Película con un imdb_id que ya existe | 1062: Duplicate entry 'tt0240772' for key 'pelicula.uq_pelicula_imdb_id' |

## 4. Errores y problemas de la carga

### Tabla 22. Errores de carga y solución

| N.º | Error o problema | Causa | Solución aplicada |
|---|---|---|---|
| 1 | En la primera carga, `calificacion` seguía sin terminar después de más de 6 minutos (las otras 16 tablas tardaron 28 s) | La clave era (user_id, pelicula_id) y el CSV viene película por película: cada fila caía en un lugar distinto del índice | La clave pasó a ser (pelicula_id, user_id), con un índice aparte por user_id, y las calificaciones de cada película se escriben ordenadas por usuario. Ahora la tabla carga en 233,7 s |
| 2 | La película con idioma original `ab` habría sido rechazada por la clave foránea `fk_pelicula_idioma` | `ab` no aparece en ningún `spoken_languages`, así que no estaba en idioma | Los idiomas que solo aparecen en `original_language` se agregan a idioma sin nombre |
| 3 | 26 idiomas no tienen nombre | 25 códigos vienen con `name` vacío en el dataset, más `ab` | `idioma.name` admite NULL |
| 4 | 4 personas (936, 3363, 29986 y 72932) traen datos distintos según la película; insertarlas tal cual habría repetido la clave de persona | El dataset repite la persona en cada crédito (anomalía de actualización) | Se guarda la primera aparición; si le falta la foto, se toma de la siguiente que la tenga |
| 5 | Listas JSON cortadas: `cast` en 37 películas, `genres` en 29, `spoken_languages` en 42, `production_countries` en 34, `belongs_to_collection` en 73 y otras 5 | El dataset corta esas columnas a un ancho fijo | Se quedan los elementos completos. Comparado con dejar la lista vacía, se cargan 1 750 personas, 2 478 actuaciones, 525 trabajos y 42 colecciones más |
| 6 | 71 textos con espacios al borde, por ejemplo la palabra clave 165803 (`telephone call` + espacio duro) | Espacios y espacios duros (`\u00a0`) del dataset que `trim` no quita | `LimpiezaJson.limpiarTexto` los quita de los nombres y textos (no toca el carácter ZWJ de los títulos en malayalam) |

Los problemas 2 a 6 se encontraron al revisar los datos antes de cargar; el 1 apareció en la carga.

## 5. Respaldo

El respaldo se hace con `mysqldump` (en Workbench: *Server → Data Export → Export to Self-Contained File*). Por consola:

```bash
mysqldump -u root -p --single-transaction --routines --triggers --result-file=peliculas_db_respaldo.sql peliculas_db
```

`--result-file` hace que el archivo quede en UTF-8 también en PowerShell (con `>` PowerShell lo guardaría en UTF-16 y no se podría restaurar). Para restaurar en una base nueva:

```bash
mysql -u root -p -e "CREATE DATABASE peliculas_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
mysql -u root -p peliculas_db -e "source peliculas_db_respaldo.sql"
```

Prueba del 26/12/2026: el respaldo de `peliculas_db` tardó 8 s y pesa 156,8 MB (50,6 MB comprimido en .zip). Se restauró en una base nueva (`peliculas_restaurada`) en 220 s: las 17 tablas quedaron con las mismas filas que la original y se volvieron a crear las 18 claves foráneas y los 12 `CHECK`.

El respaldo no se sube con el código: el `.sql` pasa el límite de 100 MB por archivo de GitHub. El `.zip` se puede adjuntar a un *Release* del repositorio y enlazar desde ahí.
