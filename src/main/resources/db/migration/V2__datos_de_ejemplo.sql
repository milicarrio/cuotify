-- Datos de EJEMPLO, los mismos que los CSV de src/main/resources.
-- Son inventados: no son promociones reales de ningún banco ni comercio.

INSERT INTO comercio (id, nombre, rubro) VALUES
    ('carrefour', 'Carrefour', 'Supermercado'),
    ('cordiez',   'Cordiez',   'Supermercado');

INSERT INTO medio_de_pago (id, nombre, tipo) VALUES
    ('naranja-x',    'Naranja X',      'TARJETA_CREDITO'),
    ('mercado-pago', 'Mercado Pago',   'BILLETERA_VIRTUAL'),
    ('galicia',      'Galicia Débito', 'TARJETA_DEBITO');

-- Los ids de beneficio los genera la base. Para cargar sus días, cada INSERT
-- devuelve el id generado (RETURNING) y el INSERT siguiente lo usa.

WITH b AS (
    INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, porcentaje, tope, vigencia_desde, vigencia_hasta)
    VALUES ('DESCUENTO', 'carrefour', 'naranja-x', 30, 6000, '2026-12-01', '2026-12-31')
    RETURNING id
)
INSERT INTO beneficio_dia (beneficio_id, dia) SELECT id, 'WEDNESDAY' FROM b;

INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, porcentaje, vigencia_desde, vigencia_hasta)
VALUES ('DESCUENTO', 'carrefour', 'mercado-pago', 15, '2026-12-01', '2026-12-31');

INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, cuotas, vigencia_desde, vigencia_hasta)
VALUES ('CUOTAS', 'carrefour', 'naranja-x', 6, '2026-12-01', '2026-12-31');

WITH b AS (
    INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, porcentaje, tope, vigencia_desde, vigencia_hasta)
    VALUES ('DESCUENTO', 'cordiez', 'galicia', 20, 4000, '2026-12-01', '2026-12-15')
    RETURNING id
)
INSERT INTO beneficio_dia (beneficio_id, dia) SELECT id, dia FROM b, (VALUES ('THURSDAY'), ('FRIDAY')) AS d (dia);

WITH b AS (
    INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, cuotas, vigencia_desde, vigencia_hasta)
    VALUES ('CUOTAS', 'cordiez', 'naranja-x', 12, '2026-12-01', '2027-01-31')
    RETURNING id
)
INSERT INTO beneficio_dia (beneficio_id, dia) SELECT id, dia FROM b, (VALUES ('SATURDAY'), ('SUNDAY')) AS d (dia);
