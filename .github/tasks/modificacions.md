---
id: modificaciones
type: tasks
status: in-progress
updated: 2026-11-23
---

# 1 Mejoras de estructura

- [x] T-350 | Mejora del controlador | status: done | deps: ...

# 2 Mejoras de funcionalidad
- [x] T-351 | Hacer que solo aparezcan los dispositivos relacionados al instrumento | status: in-progress | deps: ...
- [x] T-353 | Error desconexión de Control por duración en milisegundos fuera de rango | status: done | deps: ...
- [x] T-354 | Compatibilidad del organo | status: done | deps: ...
- [x] T-355 | Extension del logging | status: done | deps: ...
- [x] T-356 | Excepciones genericas para evitar problemas | status: done | deps: ...
- [x] T-357 | Modificar modificadores de acceso 'package-private' (cuando no se pone el modficador) por protected | status: done | deps: ...
# 3 Hotfix de conexiones
- [x] T-352 | Agregar un tono que se mande automaticamente al conectarse con supercollider para poder verificar la conexion | status: done | deps: ...
# 4 Instrumentos
+ Relacionado a las entradas, slidas y compatibilidad
- [x] T-358 | Nuevo sintetizador y cliente | status: done | deps: ninguna
- [x] T-359 | Mejora y reestructuracion de sintetizadores | status: done | deps: T-358
- [x] T-360 | Sistema base de instrumentos y dispositivos | status: done | deps: T-358, T-359
- [x] T-361 | Nuevo contrato de instrumentos | status: done | deps: T-360
- [x] T-362 | Manejo de errores en entradas e instrumentos | status: done | deps: T-361
- [x] T-363 | Plan de implementacion de limpieza de metodos | status: done | deps: T-358, T-360
- [x] T-370 | Plan Instrumento control | status: done | deps: T-358, T-359, T-360, T-361, T-362, T-363
- [x] T-371 | Selección y ciclo de vida del mando | status: done | deps: T-370
- [x] T-372 | Identificación estable de componentes | status: done | deps: T-370
- [x] T-373 | Uso de la cola de eventos JInput | status: done | deps: T-370, T-371, T-372
- [x] T-374 | Botones sostenidos del control | status: done | deps: T-370, T-372
- [x] T-375 | Joysticks y regiones | status: done | deps: T-370, T-372
- [x] T-376 | Gatillos y amplitud | status: done | deps: T-370, T-372
- [x] T-377 | Botones superiores y presiones de sticks | status: done | deps: T-370, T-372
- [x] T-378 | Flechas y control direccional | status: done | deps: T-370, T-372
- [x] T-379 | Constantes de notas con nombres representativos y integracion | status: done | deps: T-360
- [x] T-380 | Entrada del microfono | status: done | deps: T-358, T-359, T-360
- [x] T-381 | Instrumento del microfono | status: done | deps: T-358, T-359, T-360, T-380
- [x] T-390 | Plan Instrumento tableta | status: done | deps: T-358, T-359, T-360
- [x] T-394 | Área de trabajo e integración Swing | status: done | deps: T-360, T-390, T-392
- [x] T-391 | Contrato y conversión de tableta | status: done | deps: T-390
- [x] T-392 | Identidad y detección JPen | status: done | deps: T-390
- [x] T-393 | Ciclo de vida y verificación secundaria | status: done | deps: T-390, T-391, T-392
- [x] T-395 | Integración manual y cierre | status: done | deps: T-391, T-392, T-393, T-394, T-396
- [x] T-396 | Corrección del proveedor Windows Raw Input | status: done | deps: T-393
# 5 Fixes a funcionamiento II
- [x] T-400 | Eliminación de rutas antiguas del control | status: done | deps: T-370, T-372, T-373, T-374, T-375, T-376, T-377, T-378
- [x] T-401 | Minimo de amplitud para el microfono | status: done | deps: T-380, T-381
- [x] T-402 | Error de microfono, no hay cierre. | status: done | deps: T-401
- [x] T-403 | Microfono no capta señal; causa identificada en el micrófono mediante otras comprobaciones | status: done | deps: T-402
- [x] T-404 | Fallas con el sintetizador del bajo | status: done | deps: T-402
- [x] T-405 | Reproduccion del audio en sintetizador | status: done | deps: ...
- [x] T-406 | Boton actualizar dispositivos funcional y actualiza todos los dispositivos a la vez | status: done | deps: ...
- [x] T-407 | Cambios generales no fundamentales | status: done | deps: ...