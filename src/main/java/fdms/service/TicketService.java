package fdms.service;

import fdms.data.Database;
import fdms.dto.Dto.AlternativeDto;
import fdms.dto.Dto.CompensationOptionDto;
import fdms.dto.Dto.CompensationRequest;
import fdms.dto.Dto.PurchaseRequest;
import fdms.dto.Dto.RecommendationDto;
import fdms.dto.Dto.RescheduleRequest;
import fdms.dto.Dto.RescheduleResultDto;
import fdms.dto.Dto.TicketDto;
import fdms.dto.Dto.TicketOptionsDto;
import fdms.exception.ApiException;
import fdms.model.CompensationType;
import fdms.model.Flight;
import fdms.model.Passenger;
import fdms.model.Ticket;
import fdms.model.User;
import fdms.util.Money;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class TicketService {

    private final RecommendationService recommendations;

    public TicketService(RecommendationService recommendations) {
        this.recommendations = recommendations;
    }

    public List<TicketDto> myTickets(User user) {
        return Database.tickets().stream()
                .filter(t -> t.getPassenger().getUsername().equals(user.getUsername()))
                .map(TicketDto::from)
                .toList();
    }

    public List<TicketDto> allTickets() {
        return Database.tickets().stream().map(TicketDto::from).toList();
    }

    public TicketOptionsDto getOptions(User user, String ticketId) {
        Ticket ticket = ownedTicket(user, ticketId);
        Flight flight = ticket.getFlight();

        List<AlternativeDto> alternatives = List.of();
        RecommendationDto recommendation = null;
        if (flight.isDisrupted()) {
            alternatives = recommendations.rank(flight, ticket, findAlternatives(flight));
            recommendation = recommendations.recommend(flight, ticket, alternatives);
        }

        List<CompensationOptionDto> compensationOptions = Arrays.stream(CompensationType.values())
                .map(type -> new CompensationOptionDto(type, type.getLabel(), type.amountFor(ticket.getPrice())))
                .toList();

        return new TicketOptionsDto(
                TicketDto.from(ticket),
                flight.isDisrupted(),
                flight.isCompensationEligible(),
                compensationOptions,
                recommendation,
                alternatives);
    }

    public synchronized RescheduleResultDto reschedule(User user, String ticketId, RescheduleRequest req) {
        Ticket ticket = ownedTicket(user, ticketId);
        if (req == null || req.flightCode() == null) {
            throw ApiException.badRequest("flightCode wajib diisi");
        }
        Flight target = Database.findFlight(req.flightCode())
                .orElseThrow(() -> ApiException.notFound("Penerbangan tujuan tidak ditemukan"));

        long difference = ticket.reschedule(target, req.acceptSurcharge());
        return new RescheduleResultDto(
                TicketDto.from(ticket),
                difference,
                rescheduleMessage(ticket, target, difference));
    }

    public synchronized TicketDto purchase(User user, PurchaseRequest req) {
        if (!(user instanceof Passenger passenger)) {
            throw ApiException.forbidden("Hanya penumpang yang dapat membeli tiket");
        }
        if (req == null || req.flightCode() == null) {
            throw ApiException.badRequest("flightCode wajib diisi");
        }
        Flight flight = Database.findFlight(req.flightCode())
                .orElseThrow(() -> ApiException.notFound("Penerbangan tidak ditemukan"));
        if (flight.isDisrupted()) {
            throw ApiException.badRequest("Penerbangan ini tidak tersedia untuk dipesan");
        }
        flight.reserveSeat();
        Ticket ticket = new Ticket(Database.nextTicketId(), passenger, flight, flight.getAirline().getFare());
        Database.addTicket(ticket);
        return TicketDto.from(ticket);
    }

    public synchronized TicketDto escalate(User user, String ticketId) {
        Ticket ticket = ownedTicket(user, ticketId);
        ticket.escalate();
        return TicketDto.from(ticket);
    }

    public synchronized TicketDto compensation(User user, String ticketId, CompensationRequest req) {
        Ticket ticket = ownedTicket(user, ticketId);
        if (req == null || req.type() == null) {
            throw ApiException.badRequest("type wajib diisi (REFUND atau VOUCHER)");
        }
        ticket.chooseCompensation(req.type());
        return TicketDto.from(ticket);
    }

    public synchronized TicketDto noChoice(User user, String ticketId) {
        Ticket ticket = ownedTicket(user, ticketId);
        ticket.chooseNoAction();
        return TicketDto.from(ticket);
    }

    private static String rescheduleMessage(Ticket ticket, Flight target, long difference) {
        String base = "Tiket " + ticket.getId() + " dijadwal ulang ke " + target.getCode()
                + " (" + target.getAirline().getLabel() + ", berangkat " + target.getDeparture() + ").";
        if (difference > 0) {
            return base + " Mohon bayar sisa biaya " + Money.rupiah(difference) + " untuk menyelesaikan perubahan.";
        }
        if (difference < 0) {
            return base + " Selisih tarif " + Money.rupiah(-difference) + " akan dikembalikan sebagai refund.";
        }
        return base + " Tidak ada perubahan biaya.";
    }

    private Ticket ownedTicket(User user, String ticketId) {
        return Database.tickets().stream()
                .filter(t -> t.getId().equals(ticketId)
                        && t.getPassenger().getUsername().equals(user.getUsername()))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Tiket tidak ditemukan"));
    }

    private static List<Flight> findAlternatives(Flight original) {
        return Database.flights().stream()
                .filter(f -> f != original
                        && f.getRoute().equals(original.getRoute())
                        && !f.isDisrupted())
                .toList();
    }
}
