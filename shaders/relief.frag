#version 450
layout(location=0) in vec4 surface;
layout(location=0) out vec4 pixel;
layout(push_constant) uniform State {vec2 size;float time;float pan;float night;float x;float z;float pitch;float world;float altitude; uint materials[16]; uint custom; float lamp;} scene;
void main(){
    vec3 n=normalize(cross(dFdx(surface.xyz),dFdy(surface.xyz)));
    if(n.y<0.)n=-n;
    float h=surface.w;
    vec3 col=mix(vec3(.045,.23,.33),vec3(.13,.53,.44),smoothstep(0.,.31,h));
    col=mix(col,vec3(.82,.72,.38),smoothstep(.28,.64,h));
    col=mix(col,vec3(.98,.92,.83),smoothstep(.64,.91,h));
    float sun=max(0.,dot(n,normalize(vec3(.6,.85,.45))));
    col*=.58+.57*sun;
    col*=mix(vec3(1),vec3(.29,.44,.73),scene.night);
    float distanceToEye=length(surface.xyz-vec3(scene.x,scene.altitude,scene.z));
    if(scene.world>2.5){
        vec3 f=abs(fract(surface.xyz)-.5);
        float edge=min(max(f.x,f.y),min(max(f.y,f.z),max(f.z,f.x)));
        col*=1.-.16*smoothstep(.45,.5,edge)*(1.-smoothstep(6.,20.,distanceToEye));
        if(abs(n.y)<.5)col*=vec3(.9,.73,.69);
        if(h>1.)col=vec3(.07,.69,.86)+.15*sin(scene.time*2.+surface.y);
        if(scene.lamp>.5)col+=vec3(.68,.55,.31)*(1.-smoothstep(.2,10.,distanceToEye));
    }
    vec3 fog=mix(vec3(1.,.74,.55),vec3(.22,.31,.56),scene.night);
    pixel=vec4(mix(col,fog,(scene.world>2.5?smoothstep(12.,55.,distanceToEye):smoothstep(60.,620.,distanceToEye))*.85),1.);
}
