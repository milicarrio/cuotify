-- Promos por emisor y por red.
--
-- V1 y V2 no se modifican: Flyway guarda un checksum de cada migración aplicada
-- y se niega a arrancar si cambió. Una base que ya tiene datos evoluciona con
-- migraciones nuevas, igual que esta.

-- 1. Catálogo de emisores: bancos, fintechs y billeteras.

CREATE TABLE emisor (
    id     VARCHAR(50)  PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL
);

INSERT INTO emisor (id, nombre) VALUES
    ('galicia',      'Banco Galicia'),
    ('naranja-x',    'Naranja X'),
    ('mercado-pago', 'Mercado Pago');

-- 2. Cada medio de pago tiene emisor; las tarjetas, además, red.
--    La columna se agrega sin NOT NULL, se completa en las filas que ya existen,
--    y recién ahí se vuelve obligatoria.

ALTER TABLE medio_de_pago
    ADD COLUMN emisor_id VARCHAR(50) REFERENCES emisor (id),
    ADD COLUMN red       VARCHAR(20)
        CHECK (red IN ('VISA', 'MASTERCARD', 'AMERICAN_EXPRESS', 'CABAL'));

UPDATE medio_de_pago SET emisor_id = 'naranja-x',    red = 'VISA' WHERE id = 'naranja-x';
UPDATE medio_de_pago SET emisor_id = 'mercado-pago', red = NULL   WHERE id = 'mercado-pago';
UPDATE medio_de_pago SET emisor_id = 'galicia',      red = 'VISA' WHERE id = 'galicia';

ALTER TABLE medio_de_pago
    ALTER COLUMN emisor_id SET NOT NULL,
    -- La misma regla que el constructor de MedioDePago.
    ADD CONSTRAINT medio_de_pago_red_segun_tipo CHECK (
        (tipo = 'BILLETERA_VIRTUAL' AND red IS NULL)
        OR (tipo <> 'BILLETERA_VIRTUAL' AND red IS NOT NULL)
    );

INSERT INTO medio_de_pago (id, nombre, tipo, emisor_id, red) VALUES
    ('galicia-credito', 'Galicia Crédito', 'TARJETA_CREDITO', 'galicia', 'MASTERCARD');

-- 3. A qué medios aplica cada beneficio (en el dominio, Alcance): un medio
--    puntual, o una combinación de emisor, red y tipo de medio.

ALTER TABLE beneficio
    ALTER COLUMN medio_de_pago_id DROP NOT NULL,
    ADD COLUMN emisor_id  VARCHAR(50) REFERENCES emisor (id),
    ADD COLUMN red        VARCHAR(20)
        CHECK (red IN ('VISA', 'MASTERCARD', 'AMERICAN_EXPRESS', 'CABAL')),
    ADD COLUMN tipo_medio VARCHAR(20)
        CHECK (tipo_medio IN ('TARJETA_CREDITO', 'TARJETA_DEBITO', 'BILLETERA_VIRTUAL')),
    -- Las mismas reglas que el constructor de Alcance.
    ADD CONSTRAINT beneficio_alcance_con_criterio CHECK (
        medio_de_pago_id IS NOT NULL OR emisor_id IS NOT NULL OR red IS NOT NULL OR tipo_medio IS NOT NULL
    ),
    ADD CONSTRAINT beneficio_medio_puntual_solo CHECK (
        medio_de_pago_id IS NULL OR (emisor_id IS NULL AND red IS NULL AND tipo_medio IS NULL)
    ),
    ADD CONSTRAINT beneficio_billetera_sin_red CHECK (
        red IS NULL OR tipo_medio IS NULL OR tipo_medio <> 'BILLETERA_VIRTUAL'
    );

-- 4. Datos de ejemplo, los mismos que los CSV: la promo del Galicia en Cordiez
--    pasa a valer para todas sus tarjetas, y se suma una promo para crédito Visa.

UPDATE beneficio SET medio_de_pago_id = NULL, emisor_id = 'galicia'
WHERE comercio_id = 'cordiez' AND medio_de_pago_id = 'galicia';

INSERT INTO beneficio (tipo, comercio_id, red, tipo_medio, cuotas, vigencia_desde, vigencia_hasta)
VALUES ('CUOTAS', 'cordiez', 'VISA', 'TARJETA_CREDITO', 3, '2026-12-01', '2026-12-31');
