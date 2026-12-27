-- =============================================================================
-- Proyecto integrador PFR + FBD (UTPL) - Base de datos de películas
-- sql/03_consultas.sql: consultas de explotación (BD-11). Solo hacen SELECT.
--   Workbench: abrir el script y ejecutar todo (cada resultado sale en su pestaña)
--   Consola:   mysql -u root -p --table -e "source sql/03_consultas.sql"
-- =============================================================================

USE peliculas_db;

-- Consulta 1 (filtro y orden)
-- ¿Cuáles son las 10 películas que más recaudaron y cuánto ganaron frente a su presupuesto?
SELECT title AS pelicula,
       YEAR(release_date) AS anio,
       ROUND(budget / 1000000, 1) AS presupuesto_millones,
       ROUND(revenue / 1000000, 1) AS ingresos_millones,
       ROUND(revenue / budget, 1) AS veces_presupuesto
  FROM pelicula
 WHERE budget IS NOT NULL AND revenue IS NOT NULL
 ORDER BY revenue DESC
 LIMIT 10;

-- Consulta 2 (JOIN, GROUP BY y HAVING)
-- Entre las películas con al menos 5 000 calificaciones, ¿cuáles prefieren los usuarios?
SELECT p.title AS pelicula,
       COUNT(*) AS calificaciones,
       ROUND(AVG(c.rating), 2) AS promedio_usuarios,
       p.vote_average AS nota_tmdb
  FROM calificacion c
  JOIN pelicula p ON p.id = c.pelicula_id
 GROUP BY p.id, p.title, p.vote_average
HAVING COUNT(*) >= 5000
 ORDER BY promedio_usuarios DESC
 LIMIT 10;

-- Consulta 3 (JOIN, GROUP BY y HAVING)
-- ¿Qué géneros tienen al menos 100 películas y cómo se comparan en nota y presupuesto?
SELECT g.name AS genero,
       COUNT(*) AS peliculas,
       ROUND(AVG(p.vote_average), 2) AS nota_promedio,
       ROUND(AVG(p.budget) / 1000000, 1) AS presupuesto_promedio_millones
  FROM genero g
  JOIN pelicula_genero pg ON pg.genero_id = g.id
  JOIN pelicula p ON p.id = pg.pelicula_id
 GROUP BY g.id, g.name
HAVING COUNT(*) >= 100
 ORDER BY peliculas DESC;

-- Consulta 4 (JOIN de tres tablas, GROUP BY y HAVING)
-- ¿Qué directores tienen más películas en el dataset y qué nota promedio reciben?
SELECT pe.name AS director,
       COUNT(DISTINCT t.pelicula_id) AS peliculas,
       ROUND(AVG(p.vote_average), 2) AS nota_promedio,
       MIN(YEAR(p.release_date)) AS primera,
       MAX(YEAR(p.release_date)) AS ultima
  FROM trabajo t
  JOIN persona pe ON pe.id = t.persona_id
  JOIN pelicula p ON p.id = t.pelicula_id
 WHERE t.job = 'Director'
 GROUP BY pe.id, pe.name
HAVING COUNT(DISTINCT t.pelicula_id) >= 6
 ORDER BY peliculas DESC, nota_promedio DESC;

-- Consulta 5 (JOIN y subconsulta correlacionada)
-- ¿Cuál es la película con más votos de cada género?
SELECT g.name AS genero,
       p.title AS pelicula,
       p.vote_count AS votos,
       p.vote_average AS nota
  FROM genero g
  JOIN pelicula_genero pg ON pg.genero_id = g.id
  JOIN pelicula p ON p.id = pg.pelicula_id
 WHERE p.vote_count = (SELECT MAX(p2.vote_count)
                         FROM pelicula_genero pg2
                         JOIN pelicula p2 ON p2.id = pg2.pelicula_id
                        WHERE pg2.genero_id = g.id)
 ORDER BY votos DESC;

-- Consulta 6 (GROUP BY, filtro y orden)
-- ¿Cuántas películas del dataset se estrenaron en cada década y cómo cambian su duración y su nota?
SELECT FLOOR(YEAR(release_date) / 10) * 10 AS decada,
       COUNT(*) AS peliculas,
       ROUND(AVG(runtime)) AS duracion_promedio_min,
       ROUND(AVG(vote_average), 2) AS nota_promedio
  FROM pelicula
 WHERE release_date IS NOT NULL
 GROUP BY decada
 ORDER BY decada;

-- Consulta 7 (subconsultas con EXISTS y subconsultas en el SELECT)
-- ¿Qué personas actuaron en alguna película y también dirigieron otras?
SELECT pe.name AS persona,
       (SELECT COUNT(*) FROM actuacion a WHERE a.persona_id = pe.id) AS actuaciones,
       (SELECT COUNT(*) FROM trabajo t WHERE t.persona_id = pe.id AND t.job = 'Director') AS peliculas_dirigidas
  FROM persona pe
 WHERE EXISTS (SELECT 1 FROM trabajo t WHERE t.persona_id = pe.id AND t.job = 'Director')
   AND EXISTS (SELECT 1 FROM actuacion a WHERE a.persona_id = pe.id)
 ORDER BY peliculas_dirigidas DESC, actuaciones DESC
 LIMIT 10;

-- Consulta 8 (LEFT JOIN, GROUP BY y subconsulta escalar)
-- ¿En qué idiomas se filmaron originalmente las películas y qué porcentaje representa cada uno?
SELECT p.original_language AS codigo,
       COALESCE(i.name, '(sin nombre en el dataset)') AS idioma,
       COUNT(*) AS peliculas,
       ROUND(100 * COUNT(*) / (SELECT COUNT(*) FROM pelicula), 1) AS porcentaje
  FROM pelicula p
  LEFT JOIN idioma i ON i.iso_639_1 = p.original_language
 GROUP BY p.original_language, i.name
 ORDER BY peliculas DESC
 LIMIT 10;

-- Consulta 9 (subconsulta en el FROM y GROUP BY)
-- ¿Quiénes son los usuarios que más califican y qué nota ponen en promedio?
-- timestamp son segundos desde 1970-01-01 UTC: se suman a esa fecha para obtener el día
SELECT u.user_id,
       u.calificaciones,
       u.promedio,
       u.primera,
       u.ultima
  FROM (SELECT user_id,
               COUNT(*) AS calificaciones,
               ROUND(AVG(rating), 2) AS promedio,
               DATE(DATE_ADD('1970-01-01', INTERVAL MIN(timestamp) SECOND)) AS primera,
               DATE(DATE_ADD('1970-01-01', INTERVAL MAX(timestamp) SECOND)) AS ultima
          FROM calificacion
         GROUP BY user_id) AS u
 ORDER BY u.calificaciones DESC
 LIMIT 10;

-- Consulta 10 (JOIN, GROUP BY y HAVING)
-- ¿Qué países producen más películas del dataset y cuánto recaudan en promedio?
SELECT s.name AS pais,
       COUNT(*) AS peliculas,
       ROUND(AVG(p.revenue) / 1000000, 1) AS ingreso_promedio_millones,
       ROUND(AVG(p.vote_average), 2) AS nota_promedio
  FROM pais s
  JOIN pelicula_pais pp ON pp.iso_3166_1 = s.iso_3166_1
  JOIN pelicula p ON p.id = pp.pelicula_id
 GROUP BY s.iso_3166_1, s.name
HAVING COUNT(*) >= 50
 ORDER BY peliculas DESC;
