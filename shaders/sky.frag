#version 450
layout(push_constant) uniform State {vec2 size; float time; float pan; float night; float x; float z; float pitch; float world; float altitude; uint materials[16]; uint custom; float gx; float gy; float gz;} scene;
layout(location=0) out vec4 pixel;
vec3 paint(int index,vec3 fallback){
    if(scene.custom==0u)return fallback;
    uint rgb=scene.materials[index];
    return vec3(rgb>>16u,(rgb>>8u)&255u,rgb&255u)/255.;
}
float tile(vec2 pos){
    ivec2 texel=min(ivec2(fract(pos)*8.),ivec2(7));
    uint row=scene.materials[8+texel.y];
    return .76+.03*float((row>>uint(4*texel.x))&15u);
}
float hash(float x) {return fract(sin(mod(x,512.)*43.27)*952.73);}
// Column traversal through a terraced archipelago.
float elevation(vec2 p) {
    float h=sin(p.x*.23)+cos(p.y*.28)+.5*sin(dot(p,vec2(.43,.39)));
    return floor(1.45 + 1.72*h + .68*hash(p.x+37.*p.y));
}
vec3 islands(vec2 uv) {
    vec2 q=(uv-.5)*vec2(scene.size.x/scene.size.y,1.)*1.45;
    float a=scene.pan, b=scene.pitch;
    vec3 forward=vec3(sin(a),0.,cos(a));
    vec3 ray=normalize(forward*(cos(b)-q.y*sin(b))+vec3(0,sin(b)+q.y*cos(b),0)
                    +q.x*vec3(cos(a),0,-sin(a)));
    vec3 origin=vec3(scene.x,scene.altitude,scene.z);
    // The course sits entirely above the highest island.
    if(scene.gy>0. && abs(ray.z)>.0001){
        float travel=(scene.gz-origin.z)/ray.z;
        if(travel>0.){
            vec2 local=origin.xy+travel*ray.xy-vec2(scene.gx,scene.gy);
            float rim=abs(length(local)-2.25);
            if(rim<.24){
                float bands=step(.18,fract(atan(local.y,local.x)*1.91-scene.time*.32));
                vec3 tint=mix(vec3(1.,.42,.05),vec3(.02,.85,.83),bands);
                return mix(tint,vec3(1.,1.,.82),1.-smoothstep(.03,.12,rim));
            }
        }
    }
    float n=scene.night;
    vec3 mist=mix(paint(1,vec3(1.,.74,.55)),vec3(.22,.31,.56),n);
    vec3 sky=mix(mist,mix(paint(0,vec3(.21,.45,.67)),vec3(.025,.04,.14),n),smoothstep(0.,.58,ray.y));
    vec3 sun=normalize(vec3(.56,.18,.9));
    float d=length(ray-sun);
    sky+=vec3(1,.86,.58)*(.24*exp(-d*7.)+1.-smoothstep(.078,.081,d));
    // Maximum column height is floor(1.45 + 1.72*2.5 + .68) = 6.
    // Start just above that plane and skip rays fully obscured by fog.
    if(scene.world>1.5 || ray.y>=(6.01-origin.y)/41.)return sky;
    float enter=(6.01-origin.y)/ray.y;
    vec2 start=origin.xz+ray.xz*enter;
    vec2 cell=floor(start);
    vec2 inv=1./max(abs(ray.xz),vec2(.000001));
    vec2 delta=sign(ray.xz);
    vec2 edge=enter+mix(fract(start),1.-fract(start),step(vec2(0),ray.xz))*inv;
    float shade=1.;
    for(int k=0;k<64;k++){
        float h=max(0.,elevation(cell));
        float top=(h-origin.y)/ray.y;
        if(top<=min(edge.x,edge.y)){
            float t=max(enter,top);
            vec3 p=origin+ray*t;
            vec3 c=mix(paint(4,vec3(.18,.46,.37)),paint(5,vec3(.71,.83,.42)),h*.16);
            if(h==0.){
                float wave=sin(p.z*13.+scene.time*2.+sin(p.x*8.));
                c=paint(2,vec3(.055,.48,.6))+.036*wave;
                c+=vec3(1.,.73,.48)*pow(max(0.,dot(reflect(ray,vec3(0,1,0)),sun)),50.)*(.6+.4*wave);
            }else if(top<enter){
                c=mix(paint(6,vec3(.34,.19,.27)),paint(7,vec3(.88,.49,.29)),p.y*.15)*shade;
                c*=.92+.08*fract(p.y);
            }else if(h==1.)c=paint(3,vec3(.95,.72,.42));
            if(scene.custom!=0u && h>0.)
                c*=tile(top<enter ? vec2(shade<.9?p.z:p.x,-p.y) : p.xz);
            c*=mix(vec3(1.),vec3(.34,.45,.72),n);
            return mix(c,sky,smoothstep(8.,41.,t));
        }
        enter=min(edge.x,edge.y);
        if(enter>41.)break;
        if(edge.x<edge.y){edge.x+=inv.x;cell.x+=delta.x;shade=.78;}
        else {edge.y+=inv.y;cell.y+=delta.y;shade=1.;}
    }
    return sky;
}
float hill(float x) {
    return mix(hash(floor(x)),hash(floor(x)+1.),fract(x));
}
void main() {
    // The upstream blit flips the vertical axis.
    vec2 uv = gl_FragCoord.xy/scene.size;
    if(scene.world>0.5){pixel=vec4(islands(uv),1.);return;}
    float t=scene.time;
    float aspect=scene.size.x/scene.size.y;
    float x=(uv.x-.714)*aspect+scene.pan*.08;
    float y=uv.y;
    float n=scene.night;
    float r=length(vec2(x,y-.63));
    vec3 horizon=mix(paint(1,vec3(1.,.67,.38)),vec3(.31,.51,.72),n);
    vec3 high=mix(paint(0,vec3(.17,.18,.41)),vec3(.025,.052,.16),n);
    vec3 light=mix(vec3(1.,.96,.72),vec3(.75,.96,1.),n);
    vec3 c=mix(horizon,high,smoothstep(.37,1.10,y));
    c+=light*.25*exp(-r*4.);
    c=mix(c,light,1.-smoothstep(.117,.12,r));
    vec2 star=floor(uv*vec2(aspect,1)*170.);
    if(r>.125 && hash(star.x+star.y*17.17)>.994) c+=n*.46*smoothstep(.52,.95,y);
    // Silhouettes, with a different parallax speed for each ridge.
    for(int i=0;i<4;i++){
        float k=float(i);
        float u=(x+scene.pan*k*.15+t*.003*k)*(3.+k)+k*82.;
        float ridge=.42-k*.052+.14*hill(u)+.04*hill(u*3.)+.017*hill(u*10.);
        ridge+=.18*smoothstep(.20,.78,abs(x));
        if (y<ridge) {
            vec3 rock=mix(paint(7,vec3(.54,.29,.37)),vec3(.09,.23,.39),n);
            c=mix(rock,vec3(.029,.063,.145),.26*k)+.055*(ridge-y);
        }
    }
    if(y<.31){
        float ripple=hill(floor(y*230.)*5.1+sin(t*1.4+y*120.)*.9);
        float reflection=1.-smoothstep(.01,.18,abs(x+(ripple-.5)*.22));
        c=mix(high,horizon*.75,y*2.5)+reflection*light*(.15+.62*step(.52,ripple));
        c+=.035*ripple;
    }
    float u=(x+scene.pan*.63+t*.016)*4.;
    float edge=.185+.17*min(1.,abs(x))+.059*hill(u)+.025*hill(u*4.)-.28*exp(-abs(x)*3.);
    float tree=fract(u*4.)-.5;
    float h=.18*hash(floor(u*4.))+.036;
    if(y<edge || (y<edge+h*(1.-abs(tree)*2.2) && edge>.19))
        c=vec3(.026,.055,.112);
    pixel=vec4(c,1.);
}
