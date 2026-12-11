package tn.station.ski.pistes;

public record PisteResponse(long id, String namePiste, Color color, int length, int slope, boolean archived) {
}
