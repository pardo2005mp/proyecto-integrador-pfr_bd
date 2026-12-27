-- =============================================================================
-- Proyecto integrador PFR + FBD (UTPL) - Base de datos de películas
-- sql/02_verificar_carga.sql: comprobaciones después de cargar los datos (BD-10).
--   Workbench: abrir el script y ejecutar todo (cada consulta sale en su pestaña)
--   Consola:   mysql -u root -p --table -e "source sql/02_verificar_carga.sql"
-- Solo hace SELECT: no cambia nada en la base.
-- =============================================================================

USE peliculas_db;

-- 1. Filas por tabla. "esperado" es lo que escribió sbt "runMain ExportarCsv"
--    en data/salida/ (una fila por línea de cada CSV, sin el encabezado).
SELECT tabla, filas, esperado, filas = esperado AS cuadra
FROM (
            SELECT 'idioma' AS tabla, COUNT(*) AS filas, 87 AS esperado FROM idioma
  UNION ALL SELECT 'pais', COUNT(*), 94 FROM pais
  UNION ALL SELECT 'genero', COUNT(*), 20 FROM genero
  UNION ALL SELECT 'compania', COUNT(*), 3352 FROM compania
  UNION ALL SELECT 'palabra_clave', COUNT(*), 5702 FROM palabra_clave
  UNION ALL SELECT 'coleccion', COUNT(*), 281 FROM coleccion
  UNION ALL SELECT 'persona', COUNT(*), 59642 FROM persona
  UNION ALL SELECT 'usuario', COUNT(*), 253427 FROM usuario
  UNION ALL SELECT 'pelicula', COUNT(*), 3402 FROM pelicula
  UNION ALL SELECT 'pelicula_genero', COUNT(*), 6567 FROM pelicula_genero
  UNION ALL SELECT 'pelicula_compania', COUNT(*), 5693 FROM pelicula_compania
  UNION ALL SELECT 'pelicula_pais', COUNT(*), 3716 FROM pelicula_pais
  UNION ALL SELECT 'pelicula_idioma', COUNT(*), 3982 FROM pelicula_idioma
  UNION ALL SELECT 'pelicula_palabra_clave', COUNT(*), 15171 FROM pelicula_palabra_clave
  UNION ALL SELECT 'actuacion', COUNT(*), 45727 FROM actuacion
  UNION ALL SELECT 'trabajo', COUNT(*), 43467 FROM trabajo
  UNION ALL SELECT 'calificacion', COUNT(*), 5151634 FROM calificacion
) AS conteo;

-- 2. Integridad referencial: filas que apuntan a algo que no existe (todo debe dar 0).
--    Las FOREIGN KEY ya lo impiden; aquí se comprueba con LEFT JOIN.
            SELECT 'pelicula.coleccion_id -> coleccion' AS referencia, COUNT(*) AS huerfanas
              FROM pelicula p LEFT JOIN coleccion c ON c.id = p.coleccion_id
             WHERE p.coleccion_id IS NOT NULL AND c.id IS NULL
  UNION ALL SELECT 'pelicula.original_language -> idioma', COUNT(*)
              FROM pelicula p LEFT JOIN idioma i ON i.iso_639_1 = p.original_language
             WHERE p.original_language IS NOT NULL AND i.iso_639_1 IS NULL
  UNION ALL SELECT 'pelicula_genero -> pelicula y genero', COUNT(*)
              FROM pelicula_genero x LEFT JOIN pelicula p ON p.id = x.pelicula_id LEFT JOIN genero g ON g.id = x.genero_id
             WHERE p.id IS NULL OR g.id IS NULL
  UNION ALL SELECT 'pelicula_compania -> pelicula y compania', COUNT(*)
              FROM pelicula_compania x LEFT JOIN pelicula p ON p.id = x.pelicula_id LEFT JOIN compania c ON c.id = x.compania_id
             WHERE p.id IS NULL OR c.id IS NULL
  UNION ALL SELECT 'pelicula_pais -> pelicula y pais', COUNT(*)
              FROM pelicula_pais x LEFT JOIN pelicula p ON p.id = x.pelicula_id LEFT JOIN pais s ON s.iso_3166_1 = x.iso_3166_1
             WHERE p.id IS NULL OR s.iso_3166_1 IS NULL
  UNION ALL SELECT 'pelicula_idioma -> pelicula e idioma', COUNT(*)
              FROM pelicula_idioma x LEFT JOIN pelicula p ON p.id = x.pelicula_id LEFT JOIN idioma i ON i.iso_639_1 = x.iso_639_1
             WHERE p.id IS NULL OR i.iso_639_1 IS NULL
  UNION ALL SELECT 'pelicula_palabra_clave -> pelicula y palabra_clave', COUNT(*)
              FROM pelicula_palabra_clave x LEFT JOIN pelicula p ON p.id = x.pelicula_id
                   LEFT JOIN palabra_clave k ON k.id = x.palabra_clave_id
             WHERE p.id IS NULL OR k.id IS NULL
  UNION ALL SELECT 'actuacion -> pelicula y persona', COUNT(*)
              FROM actuacion x LEFT JOIN pelicula p ON p.id = x.pelicula_id LEFT JOIN persona r ON r.id = x.persona_id
             WHERE p.id IS NULL OR r.id IS NULL
  UNION ALL SELECT 'trabajo -> pelicula y persona', COUNT(*)
              FROM trabajo x LEFT JOIN pelicula p ON p.id = x.pelicula_id LEFT JOIN persona r ON r.id = x.persona_id
             WHERE p.id IS NULL OR r.id IS NULL
  UNION ALL SELECT 'calificacion -> pelicula y usuario', COUNT(*)
              FROM calificacion x LEFT JOIN pelicula p ON p.id = x.pelicula_id LEFT JOIN usuario u ON u.user_id = x.user_id
             WHERE p.id IS NULL OR u.user_id IS NULL;

-- 3. Las reglas de la limpieza se cumplen en la base (todo debe dar 0)
SELECT COUNT(CASE WHEN budget <= 0 THEN 1 END)                                   AS budget_en_0,
       COUNT(CASE WHEN revenue <= 0 THEN 1 END)                                  AS revenue_en_0,
       COUNT(CASE WHEN runtime <= 0 THEN 1 END)                                  AS runtime_en_0,
       COUNT(CASE WHEN vote_average IS NOT NULL AND vote_count = 0 THEN 1 END)   AS nota_sin_votos,
       COUNT(CASE WHEN vote_average NOT BETWEEN 0 AND 10 THEN 1 END)             AS nota_fuera_de_rango,
       COUNT(CASE WHEN imdb_id NOT REGEXP '^tt[0-9]{7,8}$' THEN 1 END)           AS imdb_sin_formato,
       COUNT(CASE WHEN status NOT IN ('Rumored', 'Planned', 'In Production', 'Post Production',
                                      'Released', 'Canceled') THEN 1 END)        AS estado_desconocido,
       COUNT(CASE WHEN TRIM(title) = '' THEN 1 END)                              AS sin_titulo
  FROM pelicula;

-- 4. Datos faltantes que dejó la limpieza en pelicula (NULL por columna)
SELECT COUNT(*)                     AS peliculas,
       COUNT(*) - COUNT(imdb_id)       AS sin_imdb_id,
       COUNT(*) - COUNT(original_language) AS sin_idioma_original,
       COUNT(*) - COUNT(release_date)  AS sin_fecha,
       COUNT(*) - COUNT(runtime)       AS sin_duracion,
       COUNT(*) - COUNT(budget)        AS sin_presupuesto,
       COUNT(*) - COUNT(revenue)       AS sin_ingresos,
       COUNT(*) - COUNT(vote_average)  AS sin_nota,
       COUNT(*) - COUNT(status)        AS sin_estado,
       COUNT(*) - COUNT(coleccion_id)  AS sin_coleccion
  FROM pelicula;

-- 5. Rangos: que los valores tengan sentido
SELECT MIN(release_date) AS primera_fecha, MAX(release_date) AS ultima_fecha,
       MIN(runtime) AS min_duracion, MAX(runtime) AS max_duracion,
       MIN(vote_average) AS min_nota, MAX(vote_average) AS max_nota
  FROM pelicula;

SELECT MIN(rating) AS min_rating, MAX(rating) AS max_rating, ROUND(AVG(rating), 3) AS promedio,
       FROM_UNIXTIME(MIN(timestamp)) AS primera_calificacion, FROM_UNIXTIME(MAX(timestamp)) AS ultima_calificacion
  FROM calificacion;

-- 6. Restricciones creadas por tabla (PRIMARY KEY, FOREIGN KEY, UNIQUE, CHECK)
SELECT table_name AS tabla,
       SUM(constraint_type = 'PRIMARY KEY') AS pk,
       SUM(constraint_type = 'FOREIGN KEY') AS fk,
       SUM(constraint_type = 'UNIQUE')      AS uq,
       SUM(constraint_type = 'CHECK')       AS ck
  FROM information_schema.table_constraints
 WHERE table_schema = 'peliculas_db'
 GROUP BY table_name
 ORDER BY table_name;

-- 7. Índices creados (PRIMARY = clave primaria)
SELECT table_name AS tabla, index_name AS indice,
       GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ', ') AS columnas,
       IF(MAX(non_unique) = 0, 'único', 'no único') AS tipo
  FROM information_schema.statistics
 WHERE table_schema = 'peliculas_db'
 GROUP BY table_name, index_name
 ORDER BY table_name, index_name;

-- 8. Las restricciones rechazan datos sucios. Estas sentencias deben FALLAR
--    (por eso van comentadas; se pueden probar una por una en Workbench):
-- INSERT INTO pelicula (id, title, original_title, popularity, vote_count, budget) VALUES (999999999, 'x', 'x', 1, 0, 0);
--     -> Error 3819: Check constraint 'ck_pelicula_budget' is violated.
-- INSERT INTO pelicula (id, title, original_title, popularity, vote_count, vote_average) VALUES (999999999, 'x', 'x', 1, 0, 7.5);
--     -> Error 3819: Check constraint 'ck_pelicula_votos' is violated.
-- INSERT INTO pelicula (id, title, original_title, popularity, vote_count, status) VALUES (999999999, 'x', 'x', 1, 0, 'Post Pro');
--     -> Error 3819: Check constraint 'ck_pelicula_status' is violated.
-- INSERT INTO pelicula_genero (pelicula_id, genero_id) VALUES (161, 999999);
--     -> Error 1452: Cannot add or update a child row: a foreign key constraint fails
-- INSERT INTO calificacion (pelicula_id, user_id, rating, timestamp) VALUES (161, 1, 7.0, 0);
--     -> Error 3819: Check constraint 'ck_calificacion_rating' is violated.
-- DELETE FROM genero WHERE id = 18;
--     -> Error 1451: Cannot delete or update a parent row (el género Drama tiene películas)
-- INSERT INTO pelicula (id, title, original_title, popularity, vote_count) VALUES (161, 'x', 'x', 1, 0);
--     -> Error 1062: Duplicate entry '161' for key 'pelicula.PRIMARY'
-- INSERT INTO pelicula (id, imdb_id, title, original_title, popularity, vote_count) VALUES (999999999, 'tt0240772', 'x', 'x', 1, 0);
--     -> Error 1062: Duplicate entry 'tt0240772' for key 'pelicula.uq_pelicula_imdb_id'
