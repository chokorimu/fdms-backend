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

    /** Tarif yang sudah dibayar penumpang, termasuk tambahan biaya reschedule. */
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

    /** Tambahan biaya jika tiket dipindah ke penerbangan tersebut. Nol jika tarifnya sama atau lebih murah. */
    public long surchargeFor(Flight target) {
        return Math.max(0, target.getAirline().getFare() - price);
    }

    /** Pindahkan tiket ke penerbangan lain pada rute yang sama. */
    public void reschedule(Flight target, boolean acceptSurcharge) {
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

        long surcharge = surchargeFor(target);
        if (surcharge > 0 && !acceptSurcharge) {
            throw new IllegalStateException(
                    "Penerbangan ini memerlukan tambahan biaya dan harus dikonfirmasi");
        }

        target.reserveSeat();   // gagal lebih dulu jika kursi penuh, kursi lama belum dilepas
        flight.releaseSeat();
        flight = target;
        price += surcharge;
        handling = Handling.RESCHEDULED;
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
