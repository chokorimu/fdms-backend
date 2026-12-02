package fdms.model;

public enum Airline {
    GARUDA("Garuda Indonesia", 1_400_000L),
    AIR_ASIA("AirAsia", 800_000L),
    LION_AIR("Lion Air", 950_000L);

    private final String label;
    private final long fare;

    Airline(String label, long fare) {
        this.label = label;
        this.fare = fare;
    }

    public String getLabel() {
        return label;
    }

    public long getFare() {
        return fare;
    }
}
