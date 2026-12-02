package fdms.data;

import fdms.model.Admin;
import fdms.model.Airline;
import fdms.model.Flight;
import fdms.model.Passenger;
import fdms.model.Ticket;
import fdms.model.User;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Penyimpanan data in-memory. Ganti dengan repository (JPA) jika database sudah tersedia.
 */
public final class Database {

    private static final Map<String, User> USERS = new LinkedHashMap<>();
    private static final Map<String, Flight> FLIGHTS = new LinkedHashMap<>();
    private static final List<Ticket> TICKETS = new ArrayList<>();
    private static int ticketSequence = 0;

    private Database() {
    }

    public static synchronized void seed() {
        USERS.clear();
        FLIGHTS.clear();
        TICKETS.clear();

        Admin admin = new Admin("admin", "admin123", "Admin FDMS");
        Passenger budi = new Passenger("budi", "budi123", "Budi");
        Passenger siti = new Passenger("siti", "siti123", "Siti");
        USERS.put(admin.getUsername(), admin);
        USERS.put(budi.getUsername(), budi);
        USERS.put(siti.getUsername(), siti);

        Flight ga101 = new Flight("GA101", Airline.GARUDA, "CGK-DPS", "08:00", 180, 150);
        Flight ga105 = new Flight("GA105", Airline.GARUDA, "CGK-DPS", "12:00", 180, 90);
        Flight ga109 = new Flight("GA109", Airline.GARUDA, "CGK-DPS", "18:00", 150, 60);
        Flight qz501 = new Flight("QZ501", Airline.AIR_ASIA, "CGK-DPS", "07:00", 180, 60);
        Flight jt200 = new Flight("JT200", Airline.LION_AIR, "CGK-SUB", "09:00", 150, 100);
        for (Flight f : List.of(ga101, ga105, ga109, qz501, jt200)) {
            addFlight(f);
        }

        TICKETS.add(new Ticket("T001", budi, ga101, ga101.getAirline().getFare()));
        TICKETS.add(new Ticket("T002", siti, ga101, ga101.getAirline().getFare()));
        ticketSequence = 2;
    }

    public static synchronized Optional<User> findUser(String username) {
        return Optional.ofNullable(USERS.get(username));
    }

    public static synchronized Optional<Flight> findFlight(String code) {
        return Optional.ofNullable(FLIGHTS.get(code.toUpperCase()));
    }

    public static synchronized String nextTicketId() {
        return String.format("T%03d", ++ticketSequence);
    }

    public static synchronized void addTicket(Ticket ticket) {
        TICKETS.add(ticket);
    }

    public static synchronized void addFlight(Flight flight) {
        FLIGHTS.put(flight.getCode(), flight);
    }

    public static synchronized boolean removeFlight(String code) {
        return FLIGHTS.remove(code.toUpperCase()) != null;
    }

    public static synchronized List<Flight> flights() {
        return List.copyOf(FLIGHTS.values());
    }

    public static synchronized List<Ticket> tickets() {
        return List.copyOf(TICKETS);
    }
}
