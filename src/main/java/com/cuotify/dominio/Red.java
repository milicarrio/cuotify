package com.cuotify.dominio;

/**
 * La red de una tarjeta. Es un enum y no un catálogo porque las redes casi nunca
 * cambian; los emisores, que aparecen seguido, sí son un catálogo ({@link Emisor}).
 */
public enum Red {
    VISA,
    MASTERCARD,
    AMERICAN_EXPRESS,
    CABAL
}
