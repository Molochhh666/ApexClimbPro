#ifdef GL_ES
precision mediump float;
#endif
varying vec4 v_color;
varying vec2 v_texCoords;
uniform sampler2D u_texture;
uniform float u_time;
uniform float u_glowStrength;
void main(){
 vec4 base=texture2D(u_texture,v_texCoords)*v_color;
 vec2 texel=vec2(0.004,0.004);
 float halo=0.0;
 halo+=texture2D(u_texture,v_texCoords+vec2(texel.x,0.0)).a;
 halo+=texture2D(u_texture,v_texCoords-vec2(texel.x,0.0)).a;
 halo+=texture2D(u_texture,v_texCoords+vec2(0.0,texel.y)).a;
 halo+=texture2D(u_texture,v_texCoords-vec2(0.0,texel.y)).a;
 halo=max(0.0,halo*0.25-base.a);
 vec3 glow=base.rgb + vec3(0.20,0.48,0.72)*halo*u_glowStrength*(0.92+0.08*sin(u_time*2.0));
 gl_FragColor=vec4(glow,base.a+halo*0.18);
}
