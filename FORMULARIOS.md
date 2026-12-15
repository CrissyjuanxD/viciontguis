# Formularios de ViciontGuis 1.21.11

El cliente anuncia la acción `viciontguis_forms_v1` al conectar. El servidor puede guardar esa capacidad por jugador hasta la desconexión y ofrecer una pantalla alternativa a clientes antiguos.

## Campo de entrada

Añade este elemento a la lista de elementos de la pantalla.

```json
{"type":"text_input","id":"clave","x":0,"y":-70,"width":110,"height":26,
 "numeric":true,"password":true,"max_length":8,"placeholder":"Código",
 "autofocus":true,"action":"confirmar_"}
```

Para texto libre omite numeric y password. El límite predeterminado es 64 y el máximo 256. Los campos normales admiten value inicial. Al actualizar la pantalla se conserva el contenido del mismo campo con la misma acción y filtros. Usa reset en true para vaciarlo.

Tab y Mayús+Tab cambian el foco. Las flechas, Inicio, Fin, Supr y Retroceso editan el campo. Intro envía la acción concatenada con el valor. Valida siempre la sesión, permisos y contenido en el servidor. Evita registrar acciones que contengan claves.

## Botones y objetos

- Añade `"field":"clave","edit":"7"` a un botón para insertar el dígito. Las órdenes especiales son `backspace`, `clear`, `reveal` y `submit`. Solo submit envía el contenido al servidor.
- Usa `"hover_color":872415231` para superponer blanco translúcido al pasar el cursor (entero ARGB) o `"disabled":true` para desactivar un botón.
- En una casilla de objeto, `"item_model":"minecraft:gancho"` selecciona el modelo del paquete de recursos. Mantén el identificador del objeto base.
- Con GuiElementBuilder añade propiedades mediante `boton.build().addProperty("field", "clave")` antes de incluir el elemento en la pantalla.

En 1.2.1, añade `"input_style":"metal"` a text_input para centrar el texto y usar el marco violeta con foco verde. Con `"invalid":true` el borde se ilumina en rojo durante 1,5 segundos al recibir el formulario.
