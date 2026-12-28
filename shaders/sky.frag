#version 450
layout(push_constant) uniform State {vec2 size; float time; float pan; float night;} scene;
layout(location=0) out vec4 pixel;
float hash(float x) {return fract(sin(mod(x,512.)*43.27)*952.73);}
float hill(float x) {
    return mix(hash(floor(x)),hash(floor(x)+1.),fract(x));
}
void main() {
    // The upstream blit flips the vertical axis.
    vec2 uv = gl_FragCoord.xy/scene.size;
    float t=scene.time;
    float aspect=scene.size.x/scene.size.y;
    float x=(uv.x-.714)*aspect+scene.pan*.08;
    float y=uv.y;
    float n=scene.night;
    float r=length(vec2(x,y-.63));
    vec3 horizon=mix(vec3(1.,.67,.38),vec3(.31,.51,.72),n);
    vec3 high=mix(vec3(.17,.18,.41),vec3(.025,.052,.16),n);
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
            vec3 rock=mix(vec3(.54,.29,.37),vec3(.09,.23,.39),n);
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
