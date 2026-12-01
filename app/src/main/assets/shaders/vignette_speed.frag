#ifdef GL_ES
precision mediump float;
#endif
varying vec4 v_color;
varying vec2 v_texCoords;
uniform sampler2D u_texture;
uniform vec2 u_resolution;
uniform float u_speed;
uniform float u_time;
uniform vec3 u_biomeTint;
void main(){
 vec2 uv=v_texCoords; vec2 center=vec2(0.5); vec2 ray=uv-center;
 float blur=clamp(u_speed*0.000018,0.0,0.014);
 vec4 col=texture2D(u_texture,uv)*0.62;
 col+=texture2D(u_texture,uv-ray*blur)*0.23;
 col+=texture2D(u_texture,uv-ray*blur*2.0)*0.15;
 float vignette=1.0-smoothstep(0.24,0.82,length((uv-center)*vec2(1.0,0.82)));
 vec3 graded=mix(col.rgb,col.rgb*u_biomeTint,0.22);
 graded*=0.88+0.12*vignette;
 gl_FragColor=vec4(graded*v_color.rgb,col.a*v_color.a);
}
