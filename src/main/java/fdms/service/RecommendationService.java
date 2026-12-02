package fdms.service;

import fdms.dto.Dto.AlternativeDto;
import fdms.dto.Dto.FlightDto;
import fdms.dto.Dto.RecommendationDto;
import fdms.model.Flight;
import fdms.model.FlightStatus;
import fdms.model.Ticket;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class RecommendationService {

    public static final String RESCHEDULE = "RESCHEDULE";
    public static final String REFUND = "REFUND";
    public static final String VOUCHER = "VOUCHER";
    public static final String NONE = "NONE";

    static final int MAX_SHIFT_MINUTES = 180;
    static final int CLEARLY_EARLIER_MINUTES = 60;

    public List<AlternativeDto> rank(Flight original, Ticket ticket, List<Flight> candidates) {
        int reference = referenceMinutes(original);
        return candidates.stream()
                .map(c -> toAlternative(c, ticket, reference))
                .sorted(Comparator.comparing((AlternativeDto a) -> !a.withinWindow())
                        .thenComparing((AlternativeDto a) -> a.surcharge() > 0)
                        .thenComparingInt(a -> Math.abs(a.shiftMinutes()))
                        .thenComparingInt(a -> -a.flight().seatsLeft()))
                .toList();
    }

    public RecommendationDto recommend(Flight original, Ticket ticket, List<AlternativeDto> ranked) {
        Optional<AlternativeDto> best = ranked.stream().filter(AlternativeDto::withinWindow).findFirst();
        boolean cancelled = original.getStatus() == FlightStatus.CANCELLED;
        boolean heavilyDelayed = original.getDelayMinutes() >= Flight.MIN_DELAY_FOR_COMPENSATION;

        if (cancelled || heavilyDelayed) {
            String cause = cancelled
                    ? "Penerbangan dibatalkan"
                    : "Penerbangan tertunda " + original.getDelayMinutes() + " menit";

            if (best.isEmpty()) {
                return new RecommendationDto(VOUCHER,
                        cause + " dan tidak ada alternatif dalam rentang " + MAX_SHIFT_MINUTES
                        + " menit. Voucher bernilai lebih besar daripada refund.");
            }
            AlternativeDto alt = best.get();
            if (alt.surcharge() == 0) {
                return new RecommendationDto(RESCHEDULE,
                        cause + " dan tersedia alternatif dalam rentang " + MAX_SHIFT_MINUTES
                        + " menit tanpa tambahan biaya.");
            }
            return new RecommendationDto(REFUND,
                    cause + ". Alternatif tersedia, tetapi tarifnya lebih mahal " + rupiah(alt.surcharge())
                    + ". Refund " + rupiah(ticket.getPrice()) + " memungkinkan Anda memilih penerbangan sendiri.");
        }

        boolean clearlyEarlier = ranked.stream().anyMatch(a ->
                a.withinWindow() && a.surcharge() == 0 && a.shiftMinutes() <= -CLEARLY_EARLIER_MINUTES);
        return clearlyEarlier
                ? new RecommendationDto(RESCHEDULE,
                    "Penerbangan tertunda kurang dari " + Flight.MIN_DELAY_FOR_COMPENSATION
                    + " menit, tetapi tersedia alternatif yang berangkat lebih awal tanpa tambahan biaya.")
                : new RecommendationDto(NONE,
                    "Penerbangan tertunda kurang dari " + Flight.MIN_DELAY_FOR_COMPENSATION
                    + " menit dan tidak ada alternatif yang jelas lebih baik tanpa tambahan biaya.");
    }

    private static AlternativeDto toAlternative(Flight candidate, Ticket ticket, int reference) {
        int shift = toMinutes(candidate.getDeparture()) - reference;
        boolean within = Math.abs(shift) <= MAX_SHIFT_MINUTES;
        long surcharge = ticket.surchargeFor(candidate);
        String reason = describeShift(shift)
                + (surcharge > 0 ? ", tambahan biaya " + rupiah(surcharge) : ", tanpa tambahan biaya")
                + (within ? "" : ", di luar rentang " + MAX_SHIFT_MINUTES + " menit");
        return new AlternativeDto(FlightDto.from(candidate), shift, within, surcharge, reason);
    }

    private static String describeShift(int shift) {
        if (shift == 0) return "berangkat pada jam acuan yang sama";
        if (shift < 0) return "berangkat " + (-shift) + " menit lebih awal dari jam acuan";
        return "berangkat " + shift + " menit lebih lambat dari jam acuan";
    }

    /** Jam acuan: jam berangkat asal, ditambah delay jika penerbangan tertunda. */
    private static int referenceMinutes(Flight f) {
        int base = toMinutes(f.getDeparture());
        return f.getStatus() == FlightStatus.DELAYED ? base + f.getDelayMinutes() : base;
    }

    private static int toMinutes(String hhmm) {
        String[] parts = hhmm.split(":");
        return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
    }

    private static String rupiah(long value) {
        return "Rp " + String.format(Locale.forLanguageTag("id-ID"), "%,d", value);
    }
}
