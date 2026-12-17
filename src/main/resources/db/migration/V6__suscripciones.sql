-- Suscripciones: planes pagos que habilitan promos propias (por ejemplo, el Plan
-- Turbo de Naranja X). Una promo puede pedir una; quien consulta dice cuáles tiene.
-- En el dominio, Suscripcion y Condiciones.suscripcionRequerida.
--
-- V1 a V5 no se modifican (Flyway verifica su checksum).

CREATE TABLE suscripcion (
    id     VARCHAR(50)  PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL
);

-- NULL si la promo no pide ninguna. La FK es la misma validación que hace el
-- lector de CSV: un id mal escrito no se puede guardar.
ALTER TABLE beneficio
    ADD COLUMN suscripcion_id VARCHAR(50) REFERENCES suscripcion (id);

-- Datos de ejemplo, los mismos que los CSV: un 25% de Naranja X en Cordiez, los
-- martes, solo con el Plan Turbo.

INSERT INTO suscripcion (id, nombre) VALUES
    ('plan-turbo', 'Plan Turbo (Naranja X)');

WITH b AS (
    INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, porcentaje, vigencia_desde, vigencia_hasta,
                           fuente, suscripcion_id)
    VALUES ('DESCUENTO', 'cordiez', 'naranja-x', 25, '2026-12-01', '2026-12-31', 'ejemplo ficticio', 'plan-turbo')
    RETURNING id
)
INSERT INTO beneficio_dia (beneficio_id, dia) SELECT id, 'TUESDAY' FROM b;
