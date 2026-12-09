-- Monto mínimo de la compra para que un beneficio aplique ("compra mínima $20.000"),
-- inclusive. NULL si no tiene. A diferencia del relevamiento, esto sí decide: es
-- parte de las condiciones (en el dominio, Condiciones.montoMinimo).
--
-- V1 a V4 no se modifican (Flyway verifica su checksum).

ALTER TABLE beneficio
    ADD COLUMN monto_minimo NUMERIC(12, 2)
        -- La misma regla que el constructor de Condiciones.
        CONSTRAINT beneficio_monto_minimo_no_negativo CHECK (monto_minimo IS NULL OR monto_minimo >= 0);

-- Datos de ejemplo, los mismos que los CSV: el 15% de Mercado Pago en Carrefour
-- pasa a pedir una compra mínima de $20.000.

UPDATE beneficio SET monto_minimo = 20000
WHERE comercio_id = 'carrefour' AND medio_de_pago_id = 'mercado-pago';
