-- =============================================================================
-- Proyecto integrador PFR + FBD (UTPL) - Base de datos de películas
-- sql/01_crear_base.sql: crea la base peliculas_db en MySQL 8.4 con las 17 tablas
-- del modelo lógico en 3FN (ver documentacion/modelo_logico/README.md).
--
-- OJO: si la base peliculas_db ya existe, la borra y la crea vacía. Así el script
-- se puede ejecutar otra vez antes de volver a cargar los datos.
--   Workbench: File > Open SQL Script... y ejecutar todo (el rayo)
--   Consola:   mysql -u root -p -e "source sql/01_crear_base.sql"
--              (en PowerShell no existe "<"; con source funciona en cualquier consola)
-- Después se cargan los datos limpios:
--   sbt "runMain ExportarCsv"      (escribe un CSV por tabla en data/salida/)
--   sbt "runMain CargarBaseDatos"  (los inserta con el pool de conexiones)
-- =============================================================================

DROP DATABASE IF EXISTS peliculas_db;

-- utf8mb4: hay títulos y nombres en chino, japonés, cirílico, árabe...
CREATE DATABASE peliculas_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE peliculas_db;

-- -----------------------------------------------------------------------------
-- Catálogos: salen de las columnas JSON del dataset
-- -----------------------------------------------------------------------------

-- Idiomas de spoken_languages y de original_language (código ISO 639-1).
-- name admite NULL: 25 códigos vienen sin nombre en el dataset y 'ab' solo
-- aparece como original_language.
CREATE TABLE idioma (
  iso_639_1 CHAR(2)     NOT NULL,
  name      VARCHAR(40) NULL,
  CONSTRAINT pk_idioma PRIMARY KEY (iso_639_1)
);

-- Países de production_countries (código ISO 3166-1)
CREATE TABLE pais (
  iso_3166_1 CHAR(2)     NOT NULL,
  name       VARCHAR(60) NOT NULL,
  CONSTRAINT pk_pais PRIMARY KEY (iso_3166_1),
  CONSTRAINT uq_pais_name UNIQUE (name)
);

CREATE TABLE genero (
  id   INT         NOT NULL,
  name VARCHAR(30) NOT NULL,
  CONSTRAINT pk_genero PRIMARY KEY (id),
  CONSTRAINT uq_genero_name UNIQUE (name)
);

-- name no es UNIQUE: 21 nombres se repiten con otro id, sin distinguir mayúsculas como compara
-- MySQL (ej. 'Showtime Networks')
CREATE TABLE compania (
  id   INT          NOT NULL,
  name VARCHAR(150) NOT NULL,
  CONSTRAINT pk_compania PRIMARY KEY (id)
);

-- name no es UNIQUE: 'telephone call' aparece con dos ids (10904 y 165803)
CREATE TABLE palabra_clave (
  id   INT          NOT NULL,
  name VARCHAR(100) NOT NULL,
  CONSTRAINT pk_palabra_clave PRIMARY KEY (id)
);

-- Sagas de belongs_to_collection
CREATE TABLE coleccion (
  id            INT          NOT NULL,
  name          VARCHAR(100) NOT NULL,
  poster_path   VARCHAR(64)  NULL,
  backdrop_path VARCHAR(64)  NULL,
  CONSTRAINT pk_coleccion PRIMARY KEY (id)
);

-- Personas de cast y crew (una misma persona puede estar en los dos).
-- gender: 0, 1 o 2 como en TMDB (el dataset no dice qué significa cada número).
CREATE TABLE persona (
  id           INT          NOT NULL,
  name         VARCHAR(100) NOT NULL,
  gender       TINYINT      NOT NULL,
  profile_path VARCHAR(64)  NULL,
  CONSTRAINT pk_persona PRIMARY KEY (id),
  CONSTRAINT ck_persona_gender CHECK (gender IN (0, 1, 2)),
  INDEX idx_persona_name (name)
);

-- Usuarios que calificaron (de ratings solo se conoce su id)
CREATE TABLE usuario (
  user_id INT NOT NULL,
  CONSTRAINT pk_usuario PRIMARY KEY (user_id)
);

-- -----------------------------------------------------------------------------
-- Película: una fila por id (ya sin duplicados)
-- Las reglas de la limpieza se repiten como CHECK: lo que la limpieza dejó en
-- NULL (budget 0, runtime 0, nota sin votos...) no puede entrar con otro valor.
-- -----------------------------------------------------------------------------
CREATE TABLE pelicula (
  id                INT           NOT NULL,
  imdb_id           VARCHAR(10)   NULL,
  title             VARCHAR(150)  NOT NULL,
  original_title    VARCHAR(150)  NOT NULL,
  original_language CHAR(2)       NULL,
  overview          TEXT          NULL,
  tagline           VARCHAR(300)  NULL,
  homepage          VARCHAR(255)  NULL,
  poster_path       VARCHAR(64)   NULL,
  release_date      DATE          NULL,
  runtime           SMALLINT      NULL,
  budget            BIGINT        NULL,
  revenue           BIGINT        NULL,
  popularity        DECIMAL(10,6) NOT NULL,
  vote_average      DECIMAL(3,1)  NULL,
  vote_count        INT           NOT NULL,
  status            VARCHAR(20)   NULL,
  adult             BOOLEAN       NOT NULL DEFAULT FALSE,
  video             BOOLEAN       NOT NULL DEFAULT FALSE,
  coleccion_id      INT           NULL,
  CONSTRAINT pk_pelicula PRIMARY KEY (id),
  CONSTRAINT uq_pelicula_imdb_id UNIQUE (imdb_id),
  CONSTRAINT fk_pelicula_coleccion FOREIGN KEY (coleccion_id) REFERENCES coleccion (id),
  CONSTRAINT fk_pelicula_idioma FOREIGN KEY (original_language) REFERENCES idioma (iso_639_1),
  CONSTRAINT ck_pelicula_id CHECK (id > 0),
  CONSTRAINT ck_pelicula_imdb_id CHECK (imdb_id REGEXP '^tt[0-9]{7,8}$'),
  CONSTRAINT ck_pelicula_runtime CHECK (runtime > 0),
  CONSTRAINT ck_pelicula_budget CHECK (budget > 0),
  CONSTRAINT ck_pelicula_revenue CHECK (revenue > 0),
  CONSTRAINT ck_pelicula_popularity CHECK (popularity >= 0),
  CONSTRAINT ck_pelicula_vote_average CHECK (vote_average BETWEEN 0 AND 10),
  CONSTRAINT ck_pelicula_vote_count CHECK (vote_count >= 0),
  CONSTRAINT ck_pelicula_votos CHECK (vote_average IS NULL OR vote_count > 0),
  CONSTRAINT ck_pelicula_status CHECK (status IN ('Rumored', 'Planned', 'In Production', 'Post Production', 'Released', 'Canceled')),
  INDEX idx_pelicula_coleccion (coleccion_id),
  INDEX idx_pelicula_original_language (original_language),
  INDEX idx_pelicula_title (title),
  INDEX idx_pelicula_release_date (release_date)
);

-- -----------------------------------------------------------------------------
-- Tablas intermedias de las relaciones N:M
-- Clave primaria compuesta (el par no se repite) e índice por la segunda columna
-- para buscar "las películas de un género", "de un país", etc.
-- Si se borra una película se borran sus filas aquí (ON DELETE CASCADE);
-- un género, país... que todavía se usa no se puede borrar (RESTRICT, por defecto).
-- -----------------------------------------------------------------------------
CREATE TABLE pelicula_genero (
  pelicula_id INT NOT NULL,
  genero_id   INT NOT NULL,
  CONSTRAINT pk_pelicula_genero PRIMARY KEY (pelicula_id, genero_id),
  CONSTRAINT fk_pelicula_genero_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_pelicula_genero_genero FOREIGN KEY (genero_id) REFERENCES genero (id),
  INDEX idx_pelicula_genero_genero (genero_id)
);

CREATE TABLE pelicula_compania (
  pelicula_id INT NOT NULL,
  compania_id INT NOT NULL,
  CONSTRAINT pk_pelicula_compania PRIMARY KEY (pelicula_id, compania_id),
  CONSTRAINT fk_pelicula_compania_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_pelicula_compania_compania FOREIGN KEY (compania_id) REFERENCES compania (id),
  INDEX idx_pelicula_compania_compania (compania_id)
);

CREATE TABLE pelicula_pais (
  pelicula_id INT     NOT NULL,
  iso_3166_1  CHAR(2) NOT NULL,
  CONSTRAINT pk_pelicula_pais PRIMARY KEY (pelicula_id, iso_3166_1),
  CONSTRAINT fk_pelicula_pais_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_pelicula_pais_pais FOREIGN KEY (iso_3166_1) REFERENCES pais (iso_3166_1),
  INDEX idx_pelicula_pais_pais (iso_3166_1)
);

-- spoken_languages (los idiomas que se hablan en la película)
CREATE TABLE pelicula_idioma (
  pelicula_id INT     NOT NULL,
  iso_639_1   CHAR(2) NOT NULL,
  CONSTRAINT pk_pelicula_idioma PRIMARY KEY (pelicula_id, iso_639_1),
  CONSTRAINT fk_pelicula_idioma_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_pelicula_idioma_idioma FOREIGN KEY (iso_639_1) REFERENCES idioma (iso_639_1),
  INDEX idx_pelicula_idioma_idioma (iso_639_1)
);

CREATE TABLE pelicula_palabra_clave (
  pelicula_id      INT NOT NULL,
  palabra_clave_id INT NOT NULL,
  CONSTRAINT pk_pelicula_palabra_clave PRIMARY KEY (pelicula_id, palabra_clave_id),
  CONSTRAINT fk_pelicula_palabra_clave_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_pelicula_palabra_clave_palabra FOREIGN KEY (palabra_clave_id) REFERENCES palabra_clave (id),
  INDEX idx_pelicula_palabra_clave_palabra (palabra_clave_id)
);

-- -----------------------------------------------------------------------------
-- Créditos: reparto (cast) y equipo técnico (crew)
-- La clave es credit_id (único en el dataset). (pelicula_id, persona_id) no sirve:
-- en 76 películas un actor tiene más de un papel y en 1977 una persona tiene
-- más de un cargo.
-- -----------------------------------------------------------------------------
CREATE TABLE actuacion (
  credit_id      CHAR(24)     NOT NULL,
  pelicula_id    INT          NOT NULL,
  persona_id     INT          NOT NULL,
  cast_id        SMALLINT     NOT NULL,
  character_name VARCHAR(300) NULL,     -- "character" del dataset (es palabra reservada en MySQL)
  cast_order     SMALLINT     NOT NULL, -- "order" del dataset (también es reservada)
  CONSTRAINT pk_actuacion PRIMARY KEY (credit_id),
  CONSTRAINT fk_actuacion_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_actuacion_persona FOREIGN KEY (persona_id) REFERENCES persona (id),
  INDEX idx_actuacion_pelicula (pelicula_id),
  INDEX idx_actuacion_persona (persona_id)
);

CREATE TABLE trabajo (
  credit_id   CHAR(24)    NOT NULL,
  pelicula_id INT         NOT NULL,
  persona_id  INT         NOT NULL,
  department  VARCHAR(30) NOT NULL,
  job         VARCHAR(80) NOT NULL,
  CONSTRAINT pk_trabajo PRIMARY KEY (credit_id),
  CONSTRAINT fk_trabajo_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_trabajo_persona FOREIGN KEY (persona_id) REFERENCES persona (id),
  INDEX idx_trabajo_pelicula (pelicula_id),
  INDEX idx_trabajo_persona (persona_id),
  INDEX idx_trabajo_job (job)
);

-- -----------------------------------------------------------------------------
-- Calificaciones (ratings): relación N:M entre usuario y película con atributos.
-- Un usuario califica una película una sola vez -> clave (pelicula_id, user_id).
-- La clave empieza por pelicula_id porque lo más común es consultar por película
-- (promedio, cantidad de votos) y porque el CSV viene película por película:
-- así la carga inserta en orden. Para buscar por usuario está idx_calificacion_usuario.
-- timestamp va como en el dataset: segundos desde 1970-01-01 UTC
-- (FROM_UNIXTIME(timestamp) lo muestra como fecha y hora).
-- -----------------------------------------------------------------------------
CREATE TABLE calificacion (
  pelicula_id INT          NOT NULL,
  user_id     INT          NOT NULL,
  rating      DECIMAL(2,1) NOT NULL,
  timestamp   INT UNSIGNED NOT NULL,
  CONSTRAINT pk_calificacion PRIMARY KEY (pelicula_id, user_id),
  CONSTRAINT fk_calificacion_pelicula FOREIGN KEY (pelicula_id) REFERENCES pelicula (id) ON DELETE CASCADE,
  CONSTRAINT fk_calificacion_usuario FOREIGN KEY (user_id) REFERENCES usuario (user_id) ON DELETE CASCADE,
  CONSTRAINT ck_calificacion_rating CHECK (rating BETWEEN 0.5 AND 5.0),
  INDEX idx_calificacion_usuario (user_id)
);

-- Para comprobar: deben salir las 17 tablas
SHOW TABLES;
