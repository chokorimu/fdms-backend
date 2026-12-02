package fdms.dto;

import fdms.model.Airline;
import fdms.model.CompensationType;
import fdms.model.Flight;
import fdms.model.FlightStatus;
import fdms.model.Handling;
import fdms.model.Role;
import fdms.model.Ticket;
import fdms.model.User;

import java.util.List;

public final class Dto {

    private Dto() {
    }

    public record LoginRequest(String username, String password) {}

    public record StatusUpdateRequest(FlightStatus status, Integer delayMinutes) {}

    public record CreateFlightRequest(String code, Airline airline, String route, String departure, Integer capacity) {}

    public record UpdateFlightRequest(Airline airline, String route, String departure, Integer capacity) {}

    public record PurchaseRequest(String flightCode) {}

    public record RescheduleRequest(String flightCode, boolean acceptSurcharge) {}

    public record CompensationRequest(CompensationType type) {}

    public record LoginResponse(String token, String username, String name, Role role) {}

    public record UserDto(String username, String name, Role role) {
        public static UserDto from(User u) {
            return new UserDto(u.getUsername(), u.getName(), u.getRole());
        }
    }

    public record AirlineDto(String code, String label, long fare) {
        public static AirlineDto from(Airline a) {
            return new AirlineDto(a.name(), a.getLabel(), a.getFare());
        }
    }

    public record FlightDto(String code, String airline, String airlineLabel, long fare,
                            String route, String departure, int capacity, int seatsTaken,
                            int seatsLeft, FlightStatus status, int delayMinutes) {
        public static FlightDto from(Flight f) {
            return new FlightDto(f.getCode(), f.getAirline().name(), f.getAirline().getLabel(),
                    f.getAirline().getFare(), f.getRoute(), f.getDeparture(), f.getCapacity(),
                    f.getSeatsTaken(), f.getSeatsLeft(), f.getStatus(), f.getDelayMinutes());
        }
    }

    public record TicketDto(String id, String passengerUsername, String passengerName,
                            FlightDto flight, Handling handling, CompensationType compensationType,
                            boolean escalated, long price) {
        public static TicketDto from(Ticket t) {
            return new TicketDto(t.getId(), t.getPassenger().getUsername(), t.getPassenger().getName(),
                    FlightDto.from(t.getFlight()), t.getHandling(), t.getCompensationType(),
                    t.isEscalated(), t.getPrice());
        }
    }

    public record CompensationOptionDto(CompensationType type, String label, long amount) {}

    public record AlternativeDto(FlightDto flight, int shiftMinutes, boolean withinWindow,
                                 long priceDifference, String reason) {}

    public record RecommendationDto(String action, String flightCode, String reason) {}

    public record RescheduleResultDto(TicketDto ticket, long priceDifference, String message) {}

    public record TicketOptionsDto(TicketDto ticket, boolean disrupted, boolean compensationEligible,
                                   List<CompensationOptionDto> compensationOptions,
                                   RecommendationDto recommendation,
                                   List<AlternativeDto> alternatives) {}

    public record DisruptionResultDto(FlightDto flight, int affectedPassengers) {}
}
