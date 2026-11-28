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
- [ ] T-362 | Manejo de errores en entradas e instrumentos: datos fuera de rango, dispositivo desconocido o desconectado, entrada sin selección, instrumento sin sintetizador, voces inexistentes y fallos al publicar o liberar | status: draft | deps: T-361
- [ ] T-362 | Limpieza de metodos | status: Todo | deps: T-358, T-360
- [ ] T-370 | Instrumento control | status: in-progress | deps: T-358, T-359, T-360s
- [ ] T-380 | Instrumento microfono | status: in-progress | deps: T-358, T-359, T-360s
- [ ] T-390 | Instrumento tableta | status: in-progress | deps: T-358, T-359, T-360s