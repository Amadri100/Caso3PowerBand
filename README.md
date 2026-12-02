# Preparación en Windows

Para una vista general del diseño, consulte [Arquitectura de PowerBand](ARQUITECTURA.md).
Para el detalle técnico de los algoritmos, bibliotecas, métodos principales y
fragmentos de código, consulte [Análisis de algoritmos y bibliotecas](ANALISIS_ALGORITMOS_LIBRERIAS.md).

## Diagrama de relaciones entre clases

```mermaid
classDiagram
    Main --> VentanaPrincipal
    Main --> FabricaControlador
    FabricaControlador ..> Controlador : crea

    VentanaPrincipal *-- PanelPrincipal
    PanelPrincipal *-- PanelConexion
    PanelPrincipal *-- PanelInstrumentos
    PanelPrincipal *-- PanelEspacioTrabajo
    PanelPrincipal *-- PanelGrabacion
    PanelPrincipal *-- PanelSesiones
    PanelPrincipal *-- PanelConfiguracion
    VentanaPrincipal --> FachadaControlador
    PanelPrincipal --> FachadaControlador
    PanelConexion --> FachadaControlador
    PanelInstrumentos --> FachadaControlador
    PanelEspacioTrabajo --> FachadaControlador
    PanelGrabacion --> FachadaControlador
    PanelSesiones --> FachadaControlador
    PanelConfiguracion --> FachadaControlador

    FachadaControlador <|.. Controlador
    FachadaControlador <|.. FachadaControladorFalsa
    Controlador *-- ControladorDispositivos
    Controlador *-- ControladorGrabaciones
    Controlador --> ObservadorEstado

    Entrada <|-- EntradaMicrofono
    Entrada <|-- EntradaControl
    Entrada <|-- EntradaTableta
    EntradaMicrofono --> Microfono
    EntradaControl --> Control
    EntradaTableta --> Tableta

    Instrumento <|-- Microfono
    Instrumento <|-- Control
    Instrumento <|-- Tableta
    ControladorDispositivos o-- Entrada
    ControladorDispositivos o-- Instrumento
    ControladorDispositivos o-- Sintetizador
    Instrumento --> Sintetizador
    Instrumento --> BusComandos
    Instrumento ..> Comando : crea

    Sintetizador <|.. PianoSintetizador
    Sintetizador <|.. BajoSintetizador
    Sintetizador <|.. OrganoSintetizador
    PianoSintetizador --> BandClient
    BajoSintetizador --> BandClient
    OrganoSintetizador --> BandClient

    Comando <|.. ComandoPuntual
    Comando <|.. ComandoSostenido
    Comando <|.. ComandoReconstruido
    ComandoSostenido <|-- ComandoInicio
    ComandoSostenido <|-- ComandoActualizacion
    ComandoSostenido <|-- ComandoFinalizacion
    ComandoSostenido --> Sintetizador
    BusComandos --> Comando
    BusComandos o-- ObservadorComandos

    ObservadorComandos <|.. Grabador
    ControladorGrabaciones *-- BusComandos
    ControladorGrabaciones *-- Grabador
    ControladorGrabaciones *-- CargadorGrabaciones
    ControladorGrabaciones *-- FinalizadorGrabacion
    ControladorGrabaciones *-- Reproductor
    ControladorGrabaciones --> ArchivosGrabacion
    Grabador --> ArchivoRegistros
    CargadorGrabaciones --> ArchivosGrabacion
    CargadorGrabaciones --> ListaGrabaciones
    CargadorGrabaciones --> BuscadorIndice
    CargadorGrabaciones --> GrabacionAbierta
    FinalizadorGrabacion --> Grabador
    FinalizadorGrabacion --> ArchivosGrabacion
    Reproductor --> GrabacionAbierta
    Reproductor --> FabricaComandosGrabados
    FabricaComandosGrabados --> ComandoGrabado
    FabricaComandosGrabados ..> Comando : reconstruye
    FabricaComandosGrabados --> Sintetizador
```

El proyecto utiliza Java 21 y Maven. Desde `powerband`, ejecute `mvn test`
para compilar el proyecto y extraer las bibliotecas nativas en
`powerband/target/natives`. En VS Code, abra la raíz del repositorio y use
la configuración **PowerBand (Windows)** para iniciar la aplicación con ese
directorio en `java.library.path`.

Para la integración de tabletas se utiliza JPen 2-150301, compatible con
Java 21. Su DLL para Windows x64 requiere un controlador de tableta compatible
con Wintab. Los artefactos se obtienen del repositorio histórico de QuPath,
fijado a un commit en el POM; ese repositorio no publica sumas de verificación
Maven para estos artefactos.

## Preparación de SuperCollider

PowerBand envía OSC por UDP a `127.0.0.1:57117` por defecto. Abra
`myband.sc` en SuperCollider IDE y evalúe el bloque entre paréntesis. Después,
evalúe `~myband.load;` y espere el mensaje
`myband: classicPiano, stringBass, organ70s loaded`. Puede evaluar
`~myband.test;` para comprobar el audio directamente en SuperCollider.

El puerto del servidor y el de PowerBand deben coincidir. Si ya hay un
servidor iniciado en otro puerto, deténgalo desde SuperCollider antes de
iniciar el servidor configurado en `myband.sc`. El estado **Conectado** de
PowerBand no confirma que SuperCollider haya recibido los mensajes UDP.

## Información de depuración

En **Configuración**, active o desactive **Información de depuración del log**
y pulse **Guardar**. La opción inicia desactivada en cada ejecución y afecta a
los eventos posteriores; no desactiva el registro normal. Cuando está activa,
el log añade el componente que registró el evento y, si hay una excepción, su
tipo, causas y ubicación inicial. Cada evento ocupa una sola línea; los saltos
de línea dentro de sus datos aparecen escapados.

El log se escribe en `powerband/logs/powerband.log` relativo al directorio desde
el que se inició la aplicación. La información de depuración puede incluir
rutas y mensajes de error del entorno local; revísela antes de compartirla.
Si no es posible escribir el log durante una notificación de desconexión o
error, se informa el fallo por la salida de errores estándar y se continúa
notificando a los observadores.

## Dispositivos por instrumento

En **Instrumentos**, pulse **Actualizar dispositivos** para consultar las
entradas y seleccione un instrumento para asignarle un dispositivo compatible.
La detección de la tableta requiere haber abierto su área de trabajo; si no
está disponible, se informa el error sin impedir consultar las otras entradas.
La captura solo se inicia para instrumentos con
dispositivo asignado. Al conectar, las asignaciones de sintetizador se cargan o
restauran; la pantalla **Espacio de trabajo** muestra el estado resumido de
cada instrumento y distingue si falta asignar un dispositivo o sintetizador.

Para usar la tableta, abra **Espacio de trabajo** y pulse **Detectar tabletas**
con la superficie visible. Luego, en **Instrumentos**, seleccione la tableta y
asigne el lápiz y un sintetizador. Para que suene, desactive **Descubrir tableta
sin emitir sonido** en Espacio de trabajo; mientras esté activado, la tableta
se detecta sin generar notas. El área de escritura está en Espacio de trabajo.
La misma pantalla permite silenciar el micrófono sin detener la captura.

En **Configuración**, ajuste **Umbral de entrada del micrófono** para cambiar
el nivel RMS mínimo que cuenta como sonido. Si el nivel cae por debajo del
umbral o deja de detectarse un tono, la nota sostenida se libera tras una pausa
breve. También se libera automáticamente si la captura deja de entregar
muestras después de un tono válido; silenciar el micrófono la libera de
inmediato. Para los eventos nuevos se suma 0,2 a la amplitud detectada antes
de aplicar los límites existentes; el resultado sigue limitado a 1.

## Grabación y sesiones

El **Espacio de trabajo** indica si la grabación está activa. En **Sesiones**
se muestra el nombre y la fecha y hora locales de cada grabación; la búsqueda
se realiza por nombre. Durante una reproducción, **Detener** la interrumpe y
libera sus voces sin detener las notas en vivo. Al reproducir de nuevo, la
sesión comienza desde el principio. Estas funciones no cambian el formato de
las grabaciones existentes.

En un mando, el gatillo derecho aumenta y el izquierdo reduce la amplitud de
las notas sostenidas; los ejes `RZ` y `Z` corresponden respectivamente a esos
gatillos en mandos JInput comunes. El control parte del 75% del nivel máximo
configurado para dejar margen al gatillo derecho; las notas de la cruz usan
ese mismo nivel y tienen duración limitada para que una liberación que el
mando no reporte no las deje sonando indefinidamente.

Los micrófonos se filtran por soporte para captura PCM de 44,1 kHz, 16 bits y
un canal. Los controles se filtran por tipo y componentes de JInput. Cuando la
API no permite distinguir dos dispositivos con los mismos datos de identidad,
se omiten ambos para evitar una selección equivocada.

JInput conserva la enumeración inicial de controles: el botón **Actualizar
dispositivos** no garantiza detectar un mando conectado o reconectado durante
la sesión. Si el mando no aparece o deja de responder, cierre PowerBand por
completo, conecte y encienda el mando y vuelva a iniciar PowerBand; después,
seleccione y asigne el control nuevamente. Desconectar y reconectar solo la
conexión con SuperCollider no reinicia JInput.

Cada dos segundos se
comprueba la presencia de los micrófonos asignados y la respuesta de los
controles asignados que no estén capturando; durante la captura, el control
comprueba su respuesta continuamente. Un fallo de `poll()` indica que el
control no responde, no necesariamente que se haya desconectado físicamente.
Java Sound puede tardar en actualizar su lista tras conectar o retirar un
micrófono; la ausencia de sonido no se considera una desconexión.

Al detectar una retirada se elimina la asignación afectada, se notifica y se
actualiza el selector cuando corresponde. La reconexión no restaura la
asignación: vuelva a seleccionarla. Si la identidad resulta ambigua, se
notifica y no se presume una retirada. JPen/Wintab procesa las notificaciones
de retirada que reciba, pero puede conservar los lápices observados y no
garantiza avisar cuando se desconectan: su presencia en la lista no confirma
que sigan conectados. No se realiza una verificación secundaria por Raw Input;
si la tableta deja de responder sin aviso, revise su conexión y reinicie
PowerBand si es necesario. Al conectar la aplicación, la captura de las
entradas asignadas se inicia en segundo plano; las entradas sin asignar
permanecen desconectadas. Los estados de conexión y los errores se muestran
en la interfaz.

## Comprobación manual en Windows

Estas comprobaciones manuales requieren dispositivos físicos y no se validan
completamente con `mvn test`:

1. Conecte un control, uno o más micrófonos y una tableta con controlador
   Wintab; ejecute `mvn test` desde `powerband` e inicie **PowerBand (Windows)**
   en VS Code. La prueba automática que consulta JPen se omite si Wintab no
   está disponible.
2. En **Instrumentos**, revise cada lista: el control y la tableta no deben
   aparecer en la lista del otro. Seleccione un micrófono, asígnele un
   sintetizador y conecte la aplicación a SuperCollider. Hable o cante y
   verifique que la entrada corresponda al micrófono elegido. Si tiene otro,
   repita con él.
3. En **Espacio de trabajo**, mantenga activado el modo de descubrimiento,
   toque la superficie y pulse **Detectar tabletas**. Verifique que no se
   produzca sonido durante el descubrimiento. Después, en **Instrumentos**,
   seleccione el lápiz y asígnele un sintetizador.
4. Vuelva a **Espacio de trabajo**, desactive el modo de descubrimiento y
   compruebe que el lápiz produce eventos musicales únicamente dentro de la
   superficie. Reactive el modo y confirme que deja de producirlos.
5. Asigne el control y el micrófono. Tanto con la aplicación conectada como
   desconectada de SuperCollider, retire cada dispositivo por separado y
   espere al menos unos segundos. Compruebe si se notifica, desaparece su
   asignación y se actualiza su selector, sin retirar las otras asignaciones.
   Java Sound y JInput pueden no reflejar inmediatamente estos cambios.
6. Reconecte cada dispositivo y actualice su lista. Verifique que no se
   reasigne automáticamente y asígnelo de nuevo si aparece. Si el control no
   reaparece o no responde, cierre PowerBand, conecte y encienda el mando y
   vuelva a iniciar la aplicación antes de seleccionarlo y asignarlo.
7. Retire la tableta asignada y observe si Wintab notifica su retirada.
   La notificación no está garantizada: una entrada recordada no demuestra
   que la tableta siga conectada. La inactividad del lápiz por sí sola no debe
   retirar la asignación.