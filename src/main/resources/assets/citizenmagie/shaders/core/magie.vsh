#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 Decal;

out vec2 bloc;
out vec3 local;
out vec3 vue;

void main() {
    bloc = UV0;
    local = Position;
    vue = Position + Decal;
    gl_Position = ProjMat * ModelViewMat * vec4(vue, 1.0);
}
