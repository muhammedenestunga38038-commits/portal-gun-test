#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 vColor;
out vec2 vUV;
out vec2 vShift;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vUV = UV0;
    // UV2: kameraya gore paralaks kaymasi (x1000 tamsayi olarak paketlenmis)
    vShift = vec2(UV2) / 1000.0;
}
