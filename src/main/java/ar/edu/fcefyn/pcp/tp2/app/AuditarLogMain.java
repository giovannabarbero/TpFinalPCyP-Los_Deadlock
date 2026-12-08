package ar.edu.fcefyn.pcp.tp2.app;

import ar.edu.fcefyn.pcp.tp2.utilities.ResultadoValidacion;
import ar.edu.fcefyn.pcp.tp2.utilities.ValidadorRegex;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Properties;
import java.util.stream.Stream;

public class AuditarLogMain {

    public static void main(String[] args) throws IOException {
        Path rutaLog = (args.length > 0)
                ? Path.of(args[0].trim())
                : buscarUltimoLogDisparos(Path.of("resultados"));

        if (rutaLog == null || !Files.exists(rutaLog)) {
            System.err.println("No se encontró el archivo de log a auditar. Pasá la ruta como argumento:");
            System.err.println("  java -cp ... ar.edu.fcefyn.pcp.tp2.app.AuditarLogMain resultados/disparos_ALEATORIA_xxxx.log");
            System.exit(1);
        }

        int invariantesEsperados = leerObjetivoDesdeConfig(Path.of("config", "config.properties"));

        System.out.println("==========================================================");
        System.out.println("AUDITORÍA DE LOG DE DISPAROS POR EXPRESIÓN REGULAR");
        System.out.println("Archivo analizado     : " + rutaLog.toAbsolutePath());
        System.out.println("Invariantes esperados : " + invariantesEsperados);
        System.out.println("==========================================================");

        ValidadorRegex validador = new ValidadorRegex();
        ResultadoValidacion resultado = validador.validarArchivo(rutaLog, invariantesEsperados, true);

        if (!resultado.esValido()) {
            System.exit(1);
        }
    }

    private static Path buscarUltimoLogDisparos(Path carpetaResultados) throws IOException {
        if (!Files.exists(carpetaResultados) || !Files.isDirectory(carpetaResultados)) {
            return null;
        }
        try (Stream<Path> archivos = Files.list(carpetaResultados)) {
            return archivos
                    .filter(p -> p.getFileName().toString().startsWith("disparos_")
                            && p.getFileName().toString().endsWith(".log"))
                    .max(Comparator.comparingLong(p -> p.toFile().lastModified()))
                    .orElse(null);
        }
    }

    private static int leerObjetivoDesdeConfig(Path rutaConfig) {
        if (!Files.exists(rutaConfig)) {
            return ValidadorRegex.INVARIANTES_ESPERADOS;
        }
        Properties props = new Properties();
        try (InputStream is = Files.newInputStream(rutaConfig)) {
            props.load(is);
            return Integer.parseInt(props.getProperty(
                    "ejecucion.objetivo.invariantes",
                    String.valueOf(ValidadorRegex.INVARIANTES_ESPERADOS)
            ).trim());
        } catch (Exception e) {
            return ValidadorRegex.INVARIANTES_ESPERADOS;
        }
    }
}