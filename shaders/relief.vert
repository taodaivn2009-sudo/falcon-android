#version 450
layout(location=0) in vec4 vertex;
layout(location=0) out vec4 surface;
layout(push_constant) uniform State {vec2 size;float time;float pan;float night;float x;float z;float pitch;float world;float altitude;} scene;
void main(){
    vec3 diff=vertex.xyz-vec3(scene.x,scene.altitude,scene.z);
    vec2 dir=vec2(sin(scene.pan),cos(scene.pan));
    float forward=dot(diff.xz,dir);
    float right=dot(diff.xz,vec2(dir.y,-dir.x));
    float depth=forward*cos(scene.pitch)+diff.y*sin(scene.pitch);
    float up=diff.y*cos(scene.pitch)-forward*sin(scene.pitch);
    gl_Position=vec4(right*scene.size.y/scene.size.x/.725,up/.725,depth-.25,depth);
    surface=vertex;
}
