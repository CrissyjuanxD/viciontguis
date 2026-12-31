# ViciontGuis

Mod de cliente para Fabric 1.21.11 que dibuja las guis que mandan los plugins: menús, HUD, barras, textos en pantalla, inventarios con diseño propio y cosas encima de las pantallas del juego. Trae una interfaz para crearlas y cambiarlas sin salir del juego.

- Va con el plugin **ViciontGuiPlugin** (repositorio ViciontGuiPluginAPI), que es donde se guarda todo. Mod y plugin se actualizan juntos.
- Necesita Fabric API.

**Descargar:** [viciontguis-1.21.11-2.0.0.jar](https://github.com/CrissyjuanxD/viciontguis/raw/1.21.11/descargas/viciontguis-1.21.11-2.0.0.jar) (mod) y [ViciontGuiPlugin-2.0.0.jar](https://github.com/CrissyjuanxD/ViciontGuiPluginAPI/raw/master/descargas/ViciontGuiPlugin-2.0.0.jar) (plugin)

![El editor](imagenes/editor.png)

La guía de la interfaz, los comandos y la API está en el [README del plugin](https://github.com/CrissyjuanxD/ViciontGuiPluginAPI). Los campos para escribir se explican en [FORMULARIOS.md](FORMULARIOS.md).

## La interfaz

La abre un op con `/viciontguis` o con el botón del menú de pausa.

- Ver todas las guis, las de los plugins y las creadas en el mod, y moverlas o cambiarlas.
- Crear pantallas, HUD, inventarios, cosas encima de otra pantalla, o rediseñar enteros el inventario y los cofres.
- Imágenes, botones, items, textos, barras, aros, rankings, slots, zonas con rueda, entidades y cabezas.
- Animaciones al aparecer, todo el rato, al pasar el cursor, al pulsar y al cambiar de puesto.
- Tipos de letra, efectos, fuentes e imágenes dentro de los textos.
- Teclas, variables, ranuras, items y las opciones de cada plugin.

![Letras](imagenes/letras.png)

![Barras](imagenes/barras.png)

Atajos al diseñar:

| Tecla | Qué hace |
| --- | --- |
| Ctrl+S | Guardar |
| Ctrl+Z, Ctrl+Y | Deshacer y rehacer |
| Ctrl+C, Ctrl+X, Ctrl+V, Ctrl+D | Copiar, cortar, pegar y duplicar |
| Ctrl+G, Ctrl+Shift+G | Unir objetos y separarlos |
| Flechas | Mover un punto (con Shift, más) |
| Av Pág, Re Pág | Poner detrás o delante |
| A | Agregar un objeto |
| G, M | Cuadrícula e imán |
| F | Ver entera |
| P | Probarla ahí mismo |
| Tab | Ocultar los paneles |

## Texturas animadas

Igual que los items del texture pack: los cuadros uno debajo de otro y el `.png.mcmeta` al lado.

## Compilar

```
./gradlew build
```

El jar queda en `build/libs`.
