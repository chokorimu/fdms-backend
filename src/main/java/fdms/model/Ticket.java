package fdms.model;

public class Ticket {

    private final String id;
    private final Passenger passenger;
    private Flight flight;
    private long price;
    private Handling handling = Handling.MENUNGGU_PILIHAN;
    private CompensationType compensationType;
    private boolean escalated = false;

    public Ticket(String id, Passenger passenger, Flight flight, long price) {
        this.id = id;
        this.passenger = passenger;
        this.flight = flight;
        this.price = price;
    }

    public String getId() {
        return id;
    }

    public Passenger getPassenger() {
        return passenger;
    }

    public Flight getFlight() {
        return flight;
    }

    /** Tarif yang berlaku untuk tiket ini saat ini. */
    public long getPrice() {
        return price;
    }

    public Handling getHandling() {
        return handling;
    }

    public CompensationType getCompensationType() {
        return compensationType;
    }

    public boolean isEscalated() {
        return escalated;
    }

    /** Selisih tarif jika tiket dipindah ke target: positif = perlu bayar, negatif = refund. */
    public long priceDifferenceFor(Flight target) {
        return target.getAirline().getFare() - price;
    }

    /** Pindahkan tiket. Mengembalikan selisih tarif (positif = bayar, negatif = refund). */
    public long reschedule(Flight target, boolean acceptSurcharge) {
        ensureOpen();
        if (target == flight) {
            throw new IllegalArgumentException("Penerbangan tujuan sama dengan penerbangan saat ini");
        }
        if (target.isDisrupted()) {
            throw new IllegalArgumentException("Penerbangan tujuan sedang terdampak");
        }
        if (!target.getRoute().equals(flight.getRoute())) {
            throw new IllegalArgumentException("Rute penerbangan tujuan berbeda");
        }

        long difference = priceDifferenceFor(target);
        if (difference > 0 && !acceptSurcharge) {
            throw new IllegalStateException(
                    "Penerbangan ini memerlukan tambahan biaya " + difference + " dan harus dikonfirmasi");
        }

        target.reserveSeat();   // gagal lebih dulu jika kursi penuh, kursi lama belum dilepas
        flight.releaseSeat();
        flight = target;
        price = target.getAirline().getFare();
        handling = Handling.RESCHEDULED;
        return difference;
    }

    public void chooseCompensation(CompensationType type) {
        ensureOpen();
        if (type == null) {
            throw new IllegalArgumentException("Bentuk kompensasi wajib dipilih");
        }
        if (!flight.isCompensationEligible()) {
            throw new IllegalArgumentException("Tidak memenuhi syarat kompensasi");
        }
        compensationType = type;
        handling = Handling.KOMPENSASI;
    }

    public void escalate() {
        ensureOpen();
        escalated = true;
    }

    public void chooseNoAction() {
        ensureOpen();
        handling = Handling.TIDAK_MEMILIH;
    }

    private void ensureOpen() {
        if (handling != Handling.MENUNGGU_PILIHAN) {
            throw new IllegalStateException("Tiket sudah diproses: " + handling);
        }
        if (!flight.isDisrupted()) {
            throw new IllegalStateException("Penerbangan tidak terdampak");
        }
    }
}
