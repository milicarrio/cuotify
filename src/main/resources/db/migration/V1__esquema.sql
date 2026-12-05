-- Esquema inicial de Cuotify.
--
-- Las reglas del dominio se repiten acá como restricciones a propósito: la base
-- puede recibir datos por otros caminos que no pasan por Java (un script, una
-- carga manual), y no debe aceptar un beneficio que el dominio rechazaría.

CREATE TABLE comercio (
    id     VARCHAR(50)  PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    rubro  VARCHAR(50)  NOT NULL
);

CREATE TABLE medio_de_pago (
    id     VARCHAR(50)  PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    tipo   VARCHAR(20)  NOT NULL
        CHECK (tipo IN ('TARJETA_CREDITO', 'TARJETA_DEBITO', 'BILLETERA_VIRTUAL'))
);

-- Una sola tabla para los dos tipos de beneficio, con "tipo" como discriminador
-- (en JPA, herencia SINGLE_TABLE). Las columnas que no corresponden al tipo
-- quedan en NULL, igual que en el CSV quedan vacías.
CREATE TABLE beneficio (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tipo             VARCHAR(10)   NOT NULL CHECK (tipo IN ('DESCUENTO', 'CUOTAS')),
    -- Foreign keys: hacen lo que en el modo CSV valida LectorCsvBeneficios.
    comercio_id      VARCHAR(50)   NOT NULL REFERENCES comercio (id),
    medio_de_pago_id VARCHAR(50)   NOT NULL REFERENCES medio_de_pago (id),
    porcentaje       NUMERIC(5, 2),
    tope             NUMERIC(12, 2),
    cuotas           INTEGER,
    vigencia_desde   DATE          NOT NULL,
    vigencia_hasta   DATE          NOT NULL,

    CONSTRAINT beneficio_vigencia_ordenada CHECK (vigencia_desde <= vigencia_hasta),
    CONSTRAINT beneficio_porcentaje_valido CHECK (porcentaje BETWEEN 0 AND 100),
    CONSTRAINT beneficio_tope_no_negativo  CHECK (tope >= 0),
    CONSTRAINT beneficio_cuotas_validas    CHECK (cuotas >= 2),
    CONSTRAINT beneficio_columnas_segun_tipo CHECK (
        (tipo = 'DESCUENTO' AND porcentaje IS NOT NULL AND cuotas IS NULL)
        OR (tipo = 'CUOTAS' AND cuotas IS NOT NULL AND porcentaje IS NULL AND tope IS NULL)
    )
);

-- La consulta principal es "los beneficios de este comercio".
CREATE INDEX beneficio_comercio_idx ON beneficio (comercio_id);

-- Los días en que vale cada beneficio. Sin filas: vale todos los días.
CREATE TABLE beneficio_dia (
    beneficio_id BIGINT     NOT NULL REFERENCES beneficio (id) ON DELETE CASCADE,
    dia          VARCHAR(9) NOT NULL
        CHECK (dia IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    PRIMARY KEY (beneficio_id, dia)
);
