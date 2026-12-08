package ar.edu.fcefyn.pcp.tp2.utilities;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ValidadorRegex {

    public static final int INVARIANTES_ESPERADOS = 200;

    // Única expresión regular con los 3 T-invariantes como alternativas (sin anclas ^$ para reemplazar en lote estilo subn)
    // Grupos capturados (lo intercalado entre transiciones del invariante):
    //   g1: entre T0 y (T1 | T4 | T6)
    //   g2: entre T1 y T2  (Camino 1)
    //   g3: entre T2 y T3  (Camino 1)
    //   g4: entre T4 y T5  (Camino 2)
    //   g5: entre T6 y T7  (Camino 3)
    //   g6: entre T7 y T8  (Camino 3)
    //   g7: entre (T3 | T5 | T8) y T9
    private static final Pattern PATRON_INVARIANTE = Pattern.compile(
            "\\bT0\\b(.*?)(?:" +
                    "\\bT1\\b(.*?)\\bT2\\b(.*?)\\bT3\\b|" +
                    "\\bT4\\b(.*?)\\bT5\\b|" +
                    "\\bT6\\b(.*?)\\bT7\\b(.*?)\\bT8\\b" +
                    ")(.*?)\\bT9\\b"
    );

    public ResultadoValidacion validarArchivo(Path rutaLog) throws IOException {
        return validarArchivo(rutaLog, INVARIANTES_ESPERADOS, true);
    }

    public ResultadoValidacion validarArchivo(Path rutaLog, int invariantesEsperados) throws IOException {
        return validarArchivo(rutaLog, invariantesEsperados, true);
    }

    public ResultadoValidacion validarArchivo(Path rutaLog, int invariantesEsperados, boolean imprimirPasadas) throws IOException {
        String contenidoCrudo = Files.readString(rutaLog);
        return validar(contenidoCrudo, invariantesEsperados, imprimirPasadas);
    }

    public ResultadoValidacion validar(String logCrudo) {
        return validar(logCrudo, INVARIANTES_ESPERADOS, false);
    }

    public ResultadoValidacion validar(String logCrudo, int invariantesEsperados) {
        return validar(logCrudo, invariantesEsperados, false);
    }

    public ResultadoValidacion validar(String logCrudo, int invariantesEsperados, boolean imprimirPasadas) {
        if (logCrudo == null || logCrudo.isBlank()) {
            if (imprimirPasadas) {
                System.out.println("El test finalizo FAIL, han sobrado: (archivo vacio)");
            }
            return new ResultadoValidacion(false, 0, 0, 0, 0, "", "El log está vacío.");
        }

        String cadenaTrabajo = extraerSecuenciaTransiciones(logCrudo);

        int c1 = 0; // Tarjeta: T0 -> T1 -> T2 -> T3 -> T9
        int c2 = 0; // Alto riesgo: T0 -> T4 -> T5 -> T9
        int c3 = 0; // Transferencia: T0 -> T6 -> T7 -> T8 -> T9
        int numeroPasada = 0;
        int reemplazadosEnPasada;

        do {
            numeroPasada++;
            reemplazadosEnPasada = 0;

            Matcher m = PATRON_INVARIANTE.matcher(cadenaTrabajo);
            StringBuilder sb = new StringBuilder();

            // Equivalente a re.subn(regex, reemplazo, linea) en Python:
            // saca todas las coincidencias no superpuestas en esta pasada y conserva lo intercalado
            while (m.find()) {
                reemplazadosEnPasada++;

                if (m.group(2) != null) {
                    c1++;
                } else if (m.group(4) != null) {
                    c2++;
                } else {
                    c3++;
                }

                String intercalado = construirIntercalado(m);
                m.appendReplacement(sb, Matcher.quoteReplacement(intercalado));
            }
            m.appendTail(sb);

            // Normalizamos espacios tras las sustituciones de la pasada
            cadenaTrabajo = sb.toString().trim().replaceAll("\\s+", " ");

            if (imprimirPasadas) {
                System.out.printf("Pasada %d -> invariantes extraidos: %d | longitud restante: %d caracteres%n",
                        numeroPasada, reemplazadosEnPasada, cadenaTrabajo.length());
            }

        } while (reemplazadosEnPasada > 0 && !cadenaTrabajo.isEmpty());

        // Si en la última pasada hubo reemplazos y quedó vacío, mostramos la pasada final en 0 igual que subn
        if (imprimirPasadas && reemplazadosEnPasada > 0 && cadenaTrabajo.isEmpty()) {
            System.out.printf("Pasada %d -> invariantes extraidos: 0 | longitud restante: 0 caracteres%n",
                    numeroPasada + 1);
        }

        int total = c1 + c2 + c3;

        if (!cadenaTrabajo.isEmpty()) {
            String msgFallo = "El test finalizo FAIL, han sobrado: " + cadenaTrabajo;
            if (imprimirPasadas) {
                System.out.println(msgFallo);
            }
            return new ResultadoValidacion(
                    false, total, c1, c2, c3, cadenaTrabajo, msgFallo
            );
        }

        if (total != invariantesEsperados) {
            String msgCantidad = String.format(
                    "El test finalizo FAIL, cantidad incorrecta de invariantes: se esperaban %d y se encontraron %d.",
                    invariantesEsperados, total
            );
            if (imprimirPasadas) {
                System.out.println(msgCantidad);
            }
            return new ResultadoValidacion(
                    false, total, c1, c2, c3, "", msgCantidad
            );
        }

        String msgOk = String.format(
                "El test finalizo OK (Total=%d | C1=%d, C2=%d, C3=%d)",
                total, c1, c2, c3
        );
        if (imprimirPasadas) {
            System.out.println(msgOk);
        }

        return new ResultadoValidacion(true, total, c1, c2, c3, "", msgOk);
    }

    private String extraerSecuenciaTransiciones(String logCrudo) {
        Matcher extractor = Pattern.compile("\\bT[0-9]+\\b").matcher(logCrudo);
        List<String> tokens = new ArrayList<>();
        while (extractor.find()) {
            tokens.add(extractor.group());
        }
        return String.join(" ", tokens);
    }

    private String construirIntercalado(Matcher m) {
        StringBuilder sb = new StringBuilder(" ");
        for (int i = 1; i <= m.groupCount(); i++) {
            String grupo = m.group(i);
            if (grupo != null && !grupo.isBlank()) {
                sb.append(grupo.trim()).append(" ");
            }
        }
        return sb.toString();
    }
}