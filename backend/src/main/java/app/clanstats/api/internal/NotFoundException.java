package app.clanstats.api.internal;

/** The requested resource does not exist; answered with status 404 and a problem detail. */
class NotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    NotFoundException(String message) {
        super(message);
    }
}
