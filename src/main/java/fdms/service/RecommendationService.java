package fdms.service;

import fdms.dto.Dto.AlternativeDto;
import fdms.dto.Dto.FlightDto;
import fdms.dto.Dto.RecommendationDto;
import fdms.model.Flight;
import fdms.model.FlightStatus;
import fdms.model.Ticket;
import fdms.util.Money;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
                        .thenComparing((AlternativeDto a) -> a.priceDifference() > 0)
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
                    ? "Penerbangan " + original.getCode() + " dibatalkan. "
                    : "Penerbangan " + original.getCode() + " tertunda " + original.getDelayMinutes() + " menit. ";

            if (best.isEmpty()) {
                return new RecommendationDto(VOUCHER, null,
                        cause + "Tidak ada alternatif dalam rentang " + MAX_SHIFT_MINUTES
                        + " menit. Voucher bernilai lebih besar daripada refund.");
            }
            AlternativeDto alt = best.get();
            if (alt.priceDifference() > 0) {
                return new RecommendationDto(REFUND, null,
                        cause + "Alternatif terdekat " + alt.flight().code() + " lebih mahal "
                        + Money.rupiah(alt.priceDifference()) + ". Refund " + Money.rupiah(ticket.getPrice())
                        + " memberi Anda kebebasan memilih penerbangan sendiri.");
            }
            return new RecommendationDto(RESCHEDULE, alt.flight().code(),
                    cause + rescheduleReason(original, alt));
        }

        Optional<AlternativeDto> earlier = ranked.stream()
                .filter(a -> a.withinWindow() && a.priceDifference() <= 0
                        && a.shiftMinutes() <= -CLEARLY_EARLIER_MINUTES)
                .findFirst();
        if (earlier.isPresent()) {
            return new RecommendationDto(RESCHEDULE, earlier.get().flight().code(),
                    rescheduleReason(original, earlier.get()));
        }
        return new RecommendationDto(NONE, null,
                "Penerbangan tertunda kurang dari " + Flight.MIN_DELAY_FOR_COMPENSATION
                + " menit dan tidak ada alternatif yang jelas lebih baik tanpa tambahan biaya.");
    }

    private static String rescheduleReason(Flight original, AlternativeDto alt) {
        String refTime = formatTime(referenceMinutes(original));
        List<String> reasons = new ArrayList<>();
        reasons.add(alt.shiftMinutes() == 0
                ? "jamnya sama dengan jam acuan " + refTime
                : "jamnya paling dekat dengan jam acuan " + refTime
                  + " (selisih " + Math.abs(alt.shiftMinutes()) + " menit)");
        if (alt.priceDifference() < 0) {
            reasons.add("lebih murah " + Money.rupiah(-alt.priceDifference()));
        }
        return "Kami merekomendasikan " + alt.flight().code() + " karena " + String.join(" dan ", reasons) + ".";
    }

    private static AlternativeDto toAlternative(Flight candidate, Ticket ticket, int reference) {
        int shift = toMinutes(candidate.getDeparture()) - reference;
        boolean within = Math.abs(shift) <= MAX_SHIFT_MINUTES;
        long difference = ticket.priceDifferenceFor(candidate);

        String priceText = difference > 0 ? ", tambahan biaya " + Money.rupiah(difference)
                : difference < 0 ? ", lebih murah " + Money.rupiah(-difference)
                : ", tarif sama";
        String reason = describeShift(shift) + priceText
                + (within ? "" : ", di luar rentang " + MAX_SHIFT_MINUTES + " menit");
        return new AlternativeDto(FlightDto.from(candidate), shift, within, difference, reason);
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

    private static String formatTime(int minutes) {
        return String.format("%02d:%02d", (minutes / 60) % 24, minutes % 60);
    }
}
