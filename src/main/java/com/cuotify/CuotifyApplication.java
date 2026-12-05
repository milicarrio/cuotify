package com.cuotify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada. Está en el paquete raíz para que Spring encuentre los
 * componentes de todos los subpaquetes, aunque solo {@code infraestructura}
 * tiene clases de Spring.
 */
@SpringBootApplication
public class CuotifyApplication {

    public static void main(String[] args) {
        SpringApplication.run(CuotifyApplication.class, args);
    }
}
