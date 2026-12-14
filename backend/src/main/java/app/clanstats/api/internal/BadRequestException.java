package app.clanstats.api.internal;

/** A request parameter is invalid; answered with status 400 and a problem detail. */
class BadRequestException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    BadRequestException(String message) {
        super(message);
    }
}
