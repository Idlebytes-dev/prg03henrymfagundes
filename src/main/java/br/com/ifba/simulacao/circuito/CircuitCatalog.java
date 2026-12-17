package br.com.ifba.simulacao.circuito;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * Carrega e expõe perfis de circuito editáveis com suporte a sobrescritas externas
 * sem alterar o código do motor de simulação.
 */
public final class CircuitCatalog {

    public static final String DEFAULT_RESOURCE = "/br/com/ifba/simulacao/circuitos.properties";
    public static final Path DEFAULT_OVERRIDE_PATH = Path.of("config", "circuitos.properties");

    private final Map<String, CircuitProfile> profilesById;

    private CircuitCatalog(Map<String, CircuitProfile> profilesById) {
        this.profilesById = Collections.unmodifiableMap(new LinkedHashMap<>(profilesById));
    }

    /**
     * Carrega o catálogo padrão embutido, mesclando sobrescritas locais em
     * {@code config/circuitos.properties} caso existam.
     */
    public static CircuitCatalog loadDefault() {
        return load(DEFAULT_RESOURCE, DEFAULT_OVERRIDE_PATH);
    }

    /**
     * Carrega o catálogo a partir de um recurso no classpath e de um arquivo
     * opcional de sobrescritas.
     */
    public static CircuitCatalog load(String resourcePath, Path externalOverridePath) {
        Properties props = new Properties();
        try (InputStream in = CircuitCatalog.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException("Recurso de circuitos não encontrado: " + resourcePath);
            }
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Falha ao carregar perfis de circuito embutidos.", ex);
        }

        if (externalOverridePath != null && Files.isRegularFile(externalOverridePath)) {
            try (var reader = Files.newBufferedReader(externalOverridePath, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException ex) {
                throw new IllegalStateException(
                        "Falha ao carregar sobrescritas de circuito em " + externalOverridePath, ex);
            }
        }
        return fromProperties(props);
    }

    public static CircuitCatalog fromProperties(Properties props) {
        Objects.requireNonNull(props, "properties não pode ser nulo");
        String idsRaw = props.getProperty("circuits", "").trim();
        if (idsRaw.isEmpty()) {
            throw new IllegalArgumentException("Propriedade 'circuits' vazia na calibração.");
        }
        Map<String, CircuitProfile> loaded = new LinkedHashMap<>();
        for (String rawId : idsRaw.split(",")) {
            String id = rawId.trim();
            if (id.isEmpty()) {
                continue;
            }
            CircuitProfile profile = parseCircuit(id, props);
            loaded.put(id, profile);
        }
        return new CircuitCatalog(loaded);
    }

    private static CircuitProfile parseCircuit(String id, Properties props) {
        String prefix = "circuit." + id + ".";
        String name = requiredString(props, prefix + "name");
        String officialName = props.getProperty(prefix + "officialName", name).trim();
        String country = requiredString(props, prefix + "country");
        int season = requiredInt(props, prefix + "season");
        int totalLaps = requiredInt(props, prefix + "totalLaps");
        int lapDistanceMeters = requiredInt(props, prefix + "lapDistanceMeters");
        long baseLapTimeMillis = requiredLong(props, prefix + "baseLapTimeMillis");
        long greenPitLossMillis = requiredLong(props, prefix + "greenPitLossMillis");
        long baselineServiceMillis = parseLongOrDefault(props, prefix + "baselineServiceMillis", 2_400L);

        String vscRaw = props.getProperty(prefix + "vscPitLossMillis", "auto").trim();
        long vscPitLossMillis;
        ValueProvenance vscProvenance;
        if (vscRaw.isEmpty() || vscRaw.equalsIgnoreCase("auto")) {
            vscPitLossMillis = CircuitProfile.applyPooledRatioMillis(
                    greenPitLossMillis, CircuitProfile.VSC_POOLED_RATIO_MILLIS);
            vscProvenance = ValueProvenance.ESTIMATED_POOLED_RATIO;
        } else {
            vscPitLossMillis = Long.parseLong(vscRaw);
            vscProvenance = parseProvenance(props, prefix + "vscProvenance", ValueProvenance.DEBRIEF_OVERRIDE);
        }

        String scRaw = props.getProperty(prefix + "scPitLossMillis", "auto").trim();
        long scPitLossMillis;
        ValueProvenance scProvenance;
        if (scRaw.isEmpty() || scRaw.equalsIgnoreCase("auto")) {
            scPitLossMillis = CircuitProfile.applyPooledRatioMillis(
                    greenPitLossMillis, CircuitProfile.SC_POOLED_RATIO_MILLIS);
            scProvenance = ValueProvenance.ESTIMATED_POOLED_RATIO;
        } else {
            scPitLossMillis = Long.parseLong(scRaw);
            scProvenance = parseProvenance(props, prefix + "scProvenance", ValueProvenance.DEBRIEF_OVERRIDE);
        }

        ValueProvenance greenProvenance = parseProvenance(
                props, prefix + "greenProvenance", ValueProvenance.MEASURED_F1_BRIEFING);

        double abrasiveness = parseDoubleOrDefault(props, prefix + "abrasivenessFactor", 1.0);
        double trackTemp = parseDoubleOrDefault(props, prefix + "trackTempCelsius", 32.0);
        long dirtyAirPenalty = parseLongOrDefault(props, prefix + "dirtyAirPenaltyMillis", 350L);
        long overtakingDelta = parseLongOrDefault(props, prefix + "overtakingDeltaMillis", 850L);
        int drsZones = (int) parseLongOrDefault(props, prefix + "drsZonesCount", 2L);
        long drsGain = parseLongOrDefault(props, prefix + "drsGainMillis", 550L);
        double fuelBurn = parseDoubleOrDefault(props, prefix + "baseFuelBurnPerLapKg", 1.65);
        long fuelEffect = parseLongOrDefault(props, prefix + "fuelEffectMillisPerKg", 35L);

        String greenNote = props.getProperty(prefix + "greenSourceNote", "Briefing oficial da Fórmula 1").trim();
        String neutralizedNote = props.getProperty(prefix + "neutralizedSourceNote",
                "Estimativa agrupada DataField OpenF1 cap. 14 (0,645 VSC / 0,547 SC)").trim();
        String eventUrl = props.getProperty(prefix + "eventUrl", "").trim();

        return new CircuitProfile(
                id, name, officialName, country, season,
                totalLaps, lapDistanceMeters, baseLapTimeMillis,
                greenPitLossMillis, vscPitLossMillis, scPitLossMillis, baselineServiceMillis,
                abrasiveness, trackTemp, dirtyAirPenalty, overtakingDelta, drsZones, drsGain,
                fuelBurn, fuelEffect, greenProvenance, vscProvenance, scProvenance,
                greenNote, neutralizedNote, eventUrl
        );
    }

    private static String requiredString(Properties props, String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Propriedade obrigatória ausente: " + key);
        }
        return value.trim();
    }

    private static int requiredInt(Properties props, String key) {
        return Integer.parseInt(requiredString(props, key));
    }

    private static long requiredLong(Properties props, String key) {
        return Long.parseLong(requiredString(props, key));
    }

    private static long parseLongOrDefault(Properties props, String key, long defaultValue) {
        String raw = props.getProperty(key);
        return (raw == null || raw.isBlank()) ? defaultValue : Long.parseLong(raw.trim());
    }

    private static double parseDoubleOrDefault(Properties props, String key, double defaultValue) {
        String raw = props.getProperty(key);
        return (raw == null || raw.isBlank()) ? defaultValue : Double.parseDouble(raw.trim());
    }

    private static ValueProvenance parseProvenance(Properties props, String key, ValueProvenance defaultValue) {
        String raw = props.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        return ValueProvenance.valueOf(raw.trim());
    }

    public List<CircuitProfile> listAll() {
        return new ArrayList<>(profilesById.values());
    }

    public Optional<CircuitProfile> findById(String id) {
        return Optional.ofNullable(profilesById.get(id));
    }

    public CircuitProfile requireById(String id) {
        CircuitProfile profile = profilesById.get(id);
        if (profile == null) {
            throw new IllegalArgumentException("Circuito não encontrado: " + id);
        }
        return profile;
    }

    public CircuitProfile defaultCircuit() {
        return requireById("interlagos-2025");
    }
}
