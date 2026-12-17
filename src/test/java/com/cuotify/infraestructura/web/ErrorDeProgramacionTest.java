package com.cuotify.infraestructura.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.cuotify.aplicacion.CompararMediosDePago;
import com.cuotify.dominio.TasaMensual;
import jakarta.servlet.ServletException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Una IllegalArgumentException que no viene de los datos del usuario es un error
 * de programación: tiene que dar 500, no un 400 que culpe a quien consulta.
 * (Pasó durante el desarrollo: un error de configuración de Spring salía como 400.)
 */
@WebMvcTest(ComparacionController.class)
class ErrorDeProgramacionTest {

    @TestConfiguration
    static class Configuracion {

        /** Un repositorio con un "bug": falla con cualquier id. */
        @Bean
        CompararMediosDePago compararMediosDePago() {
            return new CompararMediosDePago(
                    id -> {
                        throw new IllegalArgumentException("bug en el repositorio");
                    },
                    id -> Optional.empty(),
                    comercioId -> List.of(),
                    id -> Optional.empty(),
                    TasaMensual.dePorcentaje("4"),
                    Clock.systemDefaultZone());
        }
    }

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("una IllegalArgumentException interna no se disfraza de 400")
    void errorInternoNoSeManeja() {
        // MockMvc no tiene un servidor detrás: una excepción que ningún manejador
        // atrapa sale tal cual, en vez de convertirse en la página de error 500 que
        // daría Tomcat. Que salga demuestra que nadie la transformó en un 400.
        var error = assertThrows(ServletException.class,
                () -> mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=60000&medios=naranja-x")));

        assertInstanceOf(IllegalArgumentException.class, error.getCause());
        assertEquals("bug en el repositorio", error.getCause().getMessage());
    }
}
