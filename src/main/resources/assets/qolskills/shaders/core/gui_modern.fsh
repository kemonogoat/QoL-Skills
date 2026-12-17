#version 150

// Estilo "modern" de los fondos de inventario: la paleta gris de vanilla (bordes, biseles, slots)
// pasa a colores planos; lo que tiene color (flechas, llamas, iconos) se queda igual.
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec4 PanelColor;
uniform vec4 SlotColor;
uniform vec4 EdgeColor;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 c = texture(Sampler0, texCoord0);
    if (c.a < 0.004) discard;
    float hi = max(c.r, max(c.g, c.b)), lo = min(c.r, min(c.g, c.b));
    vec4 o = c;
    if (hi - lo < 0.04) {
        float v = (c.r + c.g + c.b) / 3.0;
        if (v < 0.11) o = EdgeColor;            // 0x00: borde negro / caja del jugador
        else if (v < 0.44) o = PanelColor;      // 0x37, 0x55: sombras de bisel
        else if (v < 0.66) o = SlotColor;       // 0x8B: interior de slot, flechas grises
        else o = PanelColor;                    // 0xC6 panel, 0xFF brillo
        o.a *= c.a;
    }
    fragColor = o * ColorModulator;
}
