package com.cuotify.dominio;

/** Clasificacion del medio de pago, para poder filtrar y mostrar agrupado. */
public enum TipoMedioDePago {
    TARJETA_CREDITO,
    TARJETA_DEBITO,
    BILLETERA_VIRTUAL;

    /** Las tarjetas tienen red (Visa, Mastercard...); las billeteras no. */
    public boolean esTarjeta() {
        return this != BILLETERA_VIRTUAL;
    }
}
