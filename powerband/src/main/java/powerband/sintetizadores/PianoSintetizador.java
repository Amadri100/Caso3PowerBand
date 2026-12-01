package powerband.sintetizadores;

import java.util.Objects;

public final class PianoSintetizador implements Sintetizador {

    private final BandClient bandClient;

    public PianoSintetizador(BandClient bandClient) {
        this.bandClient = Objects.requireNonNull(bandClient, "bandClient");
    }

    @Override
    public BandClient bandClient() {
        return bandClient;
    }

    @Override
    public IdSintetizador id() {
        return IdSintetizador.PIANO;
    }

    @Override
    public void ejecutarPuntual(ParametrosNota parametros) {
        Objects.requireNonNull(parametros, "parametros");
        if (parametros.duracionMs() == null) {
            throw new IllegalArgumentException(
                    "Una ejecución puntual requiere duración");
        }
        enviar("enviar el acorde de piano",
                () -> bandClient.playPiano(
                        parametros.notaMidi(),
                        parametros.duracionMs(),
                        true,
                        (float) parametros.amplitud()));
    }

    @Override
    public void iniciar(String voiceId, ParametrosNota parametros) {
        validarIdentificadorVoz(voiceId);
        Objects.requireNonNull(parametros, "parametros");
        enviar("iniciar el acorde sostenido de piano",
                () -> bandClient.startPiano(
                        voiceId,
                        parametros.notaMidi(),
                        true,
                        (float) parametros.amplitud()));
    }

    @Override
    public void actualizar(String voiceId, ParametrosNota parametros) {
        validarIdentificadorVoz(voiceId);
        Objects.requireNonNull(parametros, "parametros");
        enviar("actualizar la nota de piano",
                () -> bandClient.setPianoNote(
                        voiceId, parametros.notaMidi()));
        enviar("actualizar la amplitud de piano",
                () -> bandClient.setPianoAmplitude(
                        voiceId, (float) parametros.amplitud()));
    }

    @Override
    public void finalizar(String voiceId) {
        validarIdentificadorVoz(voiceId);
        enviar("finalizar la nota de piano",
                () -> bandClient.stopPiano(voiceId));
    }

    @Override
    public void liberarTodasLasNotas() {
        enviar("liberar todas las notas de piano",
                () -> bandClient.clearSynth("piano"));
    }

    @Override
    public boolean tieneVoz(String voiceId) {
        return voiceId != null
                && !voiceId.isBlank()
                && bandClient.isVoiceActive(voiceId);
    }

    private void validarIdentificadorVoz(String voiceId) {
        if (voiceId == null || voiceId.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador de voz no puede estar vacio");
        }
    }

}
