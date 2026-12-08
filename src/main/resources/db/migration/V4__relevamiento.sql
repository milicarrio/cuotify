-- De dónde salió cada beneficio y cuándo se chequeó (en el dominio, Relevamiento).
-- Es distinto de la vigencia: no decide si la promo aplica, informa qué tan
-- confiable es el dato. Las dos columnas son opcionales.
--
-- V1 a V3 no se modifican (Flyway verifica su checksum).

ALTER TABLE beneficio
    ADD COLUMN fuente      VARCHAR(500),
    ADD COLUMN relevado_el DATE,
    -- La misma regla que el constructor de Relevamiento: si no se sabe, NULL.
    -- "~ '\S'": tiene al menos un carácter que no es espacio, tab ni salto de línea.
    ADD CONSTRAINT beneficio_fuente_no_en_blanco CHECK (fuente IS NULL OR fuente ~ '\S');

-- Datos de ejemplo, los mismos que los CSV. Siguen siendo ficticios, y lo dicen.

UPDATE beneficio SET fuente = 'ejemplo ficticio', relevado_el = '2026-11-28'
WHERE comercio_id = 'carrefour';

UPDATE beneficio SET fuente = 'ejemplo ficticio'
WHERE comercio_id = 'cordiez' AND emisor_id = 'galicia';
