const viewer = (() => {
    const canvas = $('scene'), mode = $('mode'), cut = $('cut'), size = @SPAN@;
    const gl = canvas.getContext('webgl2', {antialias:true, alpha:false});
    const stride = size*64;
    let data, faces, count, pending = false, yaw, pitch, zoom, panX, panY;
    const active = ()=>mode.selectedIndex===0;
    // 每个可见面用四个字节记录方块位置和朝向，顶点由着色器展开。
    const vertex = `#version 300 es
    layout(location=0) in vec4 block;
    uniform vec4 camera;
    uniform vec2 scale, pan;
    out vec3 color;
    void main(){
        int f=int(block.w);
        vec2 uv=vec2(gl_VertexID & 1, gl_VertexID >> 1)-0.5;
        float side=(f%2==0)?-0.5:0.5;
        vec3 pos=block.xyz+0.5-vec3(@SPAN@.0/2.0,32.,@SPAN@.0/2.0);
        pos+=f<2?vec3(side,uv):f<4?vec3(uv.x,side,uv.y):vec3(uv,side);
        pos.y=-pos.y;
        float x=dot(pos.xz,camera.xy);
        float z=dot(pos.xz,vec2(-camera.y,camera.x));
        float y=pos.y*camera.z-z*camera.w;
        float depth=pos.y*camera.w+z*camera.z;
        gl_Position=vec4(vec2(x,y)*scale+pan,-depth/200.,1.);
        float light=f==2?1.:f==3?.40:f<2?.61:.79;
        color=mix(vec3(.29,.65,.63),vec3(.88,.96,.84),1.-block.y/64.)*light;
        color=mix(vec3(.07,.13,.17),color,clamp(.87+depth*.0018,.55,1.));
    }`;
    const fragment = `#version 300 es
    precision highp float;
    in vec3 color;
    out vec4 result;
    void main(){result=vec4(color,1.);}`;
    let program;
    function init(){
        if(!gl) throw Error('浏览器未启用 WebGL 2。');
        program=gl.createProgram();
        for(const [type,source] of [[gl.VERTEX_SHADER,vertex],[gl.FRAGMENT_SHADER,fragment]]){
            const shader=gl.createShader(type);
            gl.shaderSource(shader,source);
            gl.compileShader(shader);
            if(!gl.getShaderParameter(shader,gl.COMPILE_STATUS)) throw Error(gl.getShaderInfoLog(shader));
            gl.attachShader(program,shader);
        }
        gl.linkProgram(program);
        if(!gl.getProgramParameter(program,gl.LINK_STATUS)) throw Error(gl.getProgramInfoLog(program));
        gl.useProgram(program);
        gl.enable(gl.DEPTH_TEST);
        gl.clearColor(.035,.063,.078,1);
        gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());
        gl.enableVertexAttribArray(0);
        gl.vertexAttribPointer(0,4,gl.UNSIGNED_BYTE,false,0,0);
        gl.vertexAttribDivisor(0,1);
        const raw=atob('@VOLUME@');
        const buffer=new Uint8Array(raw.length);
        for(let i=0;i<raw.length;i++) buffer[i]=raw.charCodeAt(i);
        data=new Float64Array(buffer.buffer);
        faces=new Uint32Array(262144);
    }
    function face(code){
        if(count===faces.length){
            const larger=new Uint32Array(count*2);
            larger.set(faces);
            faces=larger;
        }
        faces[count++]=code;
    }
    function mesh(){
        const first=+cut.value-1;
        const offsets=Array.from({length:63},(_,i)=>comparing?original[i]:interpolate(i));
        count=0;
        for(let z=0;z<size;z++) for(let i=first;i<63;i++){
            const limit=-offsets[i];
            let k=z*stride+i*size;
            for(let x=0;x<size;x++,k++){
                if(data[k]<=limit) continue;
                const pos=x|(i<<8)|(z<<16);
                if(!x || data[k-1]<=limit) face(pos);
                if(x===size-1 || data[k+1]<=limit) face(pos|(1<<24));
                if(i===first || data[k-size]<=-offsets[i-1]) face(pos|(2<<24));
                if(i===62 || data[k+size]<=-offsets[i+1]) face(pos|(3<<24));
                if(!z || data[k-stride]<=limit) face(pos|(4<<24));
                if(z===size-1 || data[k+stride]<=limit) face(pos|(5<<24));
            }
        }
        gl.bufferData(gl.ARRAY_BUFFER,faces.subarray(0,count),gl.DYNAMIC_DRAW);
        $('help').textContent=count ? size+' × '+size+' 格 · 中心 X '+(left+256)+' / Z '+planes[8]+
            '　左键旋转，右键平移，滚轮缩放。' : '当前范围内没有正密度方块。';
    }
    function paint(){
        if(!active() || !program) return;
        const w=canvas.width,h=canvas.height;
        const unit=zoom*Math.min(w/(size*1.55),h/(size*.84));
        gl.viewport(0,0,w,h);
        gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
        gl.uniform4f(gl.getUniformLocation(program,'camera'),Math.cos(yaw),Math.sin(yaw),Math.cos(pitch),Math.sin(pitch));
        gl.uniform2f(gl.getUniformLocation(program,'scale'),2*unit/w,2*unit/h);
        gl.uniform2f(gl.getUniformLocation(program,'pan'),panX,panY);
        gl.drawArraysInstanced(gl.TRIANGLE_STRIP,0,4,count);
    }
    function refresh(){
        $('topY').textContent='Y = −'+cut.value;
        if(pending) return;
        pending=true;
        requestAnimationFrame(()=>{
            pending=false;
            if(active()){mesh();paint()}
        });
    }
    function resize(){
        if(!active()) return;
        const ratio=Math.min(2,devicePixelRatio);
        canvas.width=canvas.clientWidth*ratio;
        canvas.height=canvas.clientHeight*ratio;
        paint();
    }
    function home(){
        yaw=.56; pitch=.34; zoom=1; panX=0; panY=.08;
        paint();
    }
    canvas.oncontextmenu=e=>e.preventDefault();
    canvas.onpointerdown=e=>canvas.setPointerCapture(e.pointerId);
    canvas.onpointermove=e=>{
        if(!canvas.hasPointerCapture(e.pointerId)) return;
        if(e.buttons===1 && !e.shiftKey){
            yaw+=e.movementX*.008;
            pitch=clamp(pitch+e.movementY*.008,-1.57,1.57);
        }else{
            panX+=2*e.movementX/canvas.clientWidth;
            panY-=2*e.movementY/canvas.clientHeight;
        }
        paint();
    };
    canvas.onwheel=e=>{
        e.preventDefault();
        zoom=clamp(zoom*Math.exp(-e.deltaY*.001),.2,12);
        paint();
    };
    $('home').onclick=home;
    cut.oninput=refresh;
    mode.onchange=()=>{
        document.body.classList.toggle('volume',active());
        resize();
        render();
    };
    function start(){
        try{init();home()}
        catch(error){
            mode.selectedIndex=1;
            mode.options[0].disabled=true;
            $('info').textContent='三维预览不可用。'+error.message;
        }
        mode.onchange();
    }
    return {start,refresh,resize};
})();
