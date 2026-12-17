package br.com.ifba.simulacao.modelo;

import java.util.List;
import java.util.Objects;

/**
 * Perfil imutável de um piloto/carro no grid de 20 carros da simulação.
 */
public record DriverProfile(
        int carNumber,
        String code,
        String fullName,
        String teamName,
        String teamColorHex,
        long basePaceOffsetMillis
) {
    public DriverProfile {
        Objects.requireNonNull(code, "código do piloto é obrigatório");
        Objects.requireNonNull(fullName, "nome do piloto é obrigatório");
        Objects.requireNonNull(teamName, "equipe é obrigatória");
        Objects.requireNonNull(teamColorHex, "cor da equipe é obrigatória");
        if (carNumber < 1 || carNumber > 99) {
            throw new IllegalArgumentException("Número do carro inválido: " + carNumber);
        }
    }

    public String displayLabel() {
        return "#" + carNumber + " " + code + " — " + fullName + " (" + teamName + ")";
    }

    /**
     * Grid determinístico de 20 carros para as simulações do ApexOptima.
     */
    public static List<DriverProfile> defaultGrid() {
        return List.of(
                new DriverProfile(1, "VER", "Max Verstappen", "Red Bull Racing", "#3671C6", -180L),
                new DriverProfile(4, "NOR", "Lando Norris", "McLaren", "#FF8000", -160L),
                new DriverProfile(16, "LEC", "Charles Leclerc", "Ferrari", "#E8002D", -145L),
                new DriverProfile(81, "PIA", "Oscar Piastri", "McLaren", "#FF8000", -120L),
                new DriverProfile(44, "HAM", "Lewis Hamilton", "Ferrari", "#E8002D", -105L),
                new DriverProfile(63, "RUS", "George Russell", "Mercedes", "#27F4D2", -80L),
                new DriverProfile(12, "ANT", "Andrea Kimi Antonelli", "Mercedes", "#27F4D2", -30L),
                new DriverProfile(5, "BOR", "Gabriel Bortoleto", "Sauber", "#52E252", 10L),
                new DriverProfile(14, "ALO", "Fernando Alonso", "Aston Martin", "#229971", 60L),
                new DriverProfile(55, "SAI", "Carlos Sainz", "Williams", "#64C4FF", 95L),
                new DriverProfile(23, "ALB", "Alexander Albon", "Williams", "#64C4FF", 150L),
                new DriverProfile(10, "GAS", "Pierre Gasly", "Alpine", "#FF87BC", 210L),
                new DriverProfile(31, "OCO", "Esteban Ocon", "Haas", "#B6BABD", 260L),
                new DriverProfile(22, "TSU", "Yuki Tsunoda", "Red Bull Racing", "#3671C6", 295L),
                new DriverProfile(27, "HUL", "Nico Hulkenberg", "Sauber", "#52E252", 340L),
                new DriverProfile(18, "STR", "Lance Stroll", "Aston Martin", "#229971", 390L),
                new DriverProfile(30, "LAW", "Liam Lawson", "Racing Bulls", "#6692FF", 435L),
                new DriverProfile(6, "HAD", "Isack Hadjar", "Racing Bulls", "#6692FF", 480L),
                new DriverProfile(87, "BEA", "Oliver Bearman", "Haas", "#B6BABD", 540L),
                new DriverProfile(43, "COL", "Franco Colapinto", "Alpine", "#FF87BC", 590L)
        );
    }

    public static DriverProfile findByNumber(int carNumber) {
        return defaultGrid().stream()
                .filter(d -> d.carNumber() == carNumber)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Carro não encontrado no grid: #" + carNumber));
    }
}
