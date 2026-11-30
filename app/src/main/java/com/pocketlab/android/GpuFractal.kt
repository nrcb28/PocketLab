package com.pocketlab.android

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES30
import android.opengl.GLES31
import com.pocketlab.domain.ComplexValue
import com.pocketlab.domain.FractalMath
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Optional OpenGL ES 3.1 compute preview. FP32, not a deep-zoom or certified renderer.
 * All EGL/GL resources are owned and released on the calling thread. */
internal object GpuFractal {
    private const val SHADER="""#version 310 es
precision highp float;
precision highp int;
layout(local_size_x=8,local_size_y=8) in;
layout(std430,binding=0) buffer Output { uint steps[]; };
uniform int n;
uniform int cap;
uniform int julia;
uniform vec2 center;
uniform vec2 constantValue;
uniform float span;
void main(){
    uvec2 p=gl_GlobalInvocationID.xy;
    if(p.x>=uint(n)||p.y>=uint(n))return;
    vec2 q=center+vec2(float(p.x)/float(n-1)-0.5,0.5-float(p.y)/float(n-1))*span;
    vec2 c=julia==1?constantValue:q;
    vec2 z=julia==1?q:vec2(0.0);
    uint k=0u;
    while(k<uint(cap)&&dot(z,z)<=4.0){
        z=vec2(z.x*z.x-z.y*z.y,2.0*z.x*z.y)+c;
        k++;
    }
    steps[p.y*uint(n)+p.x]=k;
}
"""
    private val sharedDisplay by lazy{
        val d=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version=IntArray(2)
        if(d!=EGL14.EGL_NO_DISPLAY&&EGL14.eglInitialize(d,version,0,version,1))d else EGL14.EGL_NO_DISPLAY
    }
    fun render(julia:ComplexValue?,cx:Double,cy:Double,span:Double,size:Int,iterations:Int):FractalMath.Raster?{
        require(size in 64..512&&iterations in 16..512&&cx.isFinite()&&cy.isFinite()&&abs(cx)<=4&&abs(cy)<=4&&span in 1e-12..8.0)
        require(julia==null||(abs(julia.re)<=4&&abs(julia.im)<=4))
        if(span<0.01)return null // FP32 is intentionally not used for deep zoom.
        val display=sharedDisplay
        if(display==EGL14.EGL_NO_DISPLAY)return null
        // Never disturb a GL context owned by another renderer.
        if(EGL14.eglGetCurrentContext()!=EGL14.EGL_NO_CONTEXT)return null
        var context=EGL14.EGL_NO_CONTEXT;var surface=EGL14.EGL_NO_SURFACE
        var shader=0;var program=0;val buffer=IntArray(1);var current=false
        try{
            val configs=arrayOfNulls<EGLConfig>(1);val count=IntArray(1)
            val attrs=intArrayOf(EGL14.EGL_SURFACE_TYPE,EGL14.EGL_PBUFFER_BIT,EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_NONE)
            if(!EGL14.eglChooseConfig(display,attrs,0,configs,0,1,count,0)||count[0]==0)return null
            val config=configs[0]?:return null
            context=EGL14.eglCreateContext(display,config,EGL14.EGL_NO_CONTEXT,intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE),0)
            if(context==EGL14.EGL_NO_CONTEXT)return null
            surface=EGL14.eglCreatePbufferSurface(display,config,intArrayOf(EGL14.EGL_WIDTH,1,EGL14.EGL_HEIGHT,1,EGL14.EGL_NONE),0)
            if(surface==EGL14.EGL_NO_SURFACE||!EGL14.eglMakeCurrent(display,surface,surface,context))return null
            current=true
            val major=IntArray(1);val minor=IntArray(1)
            GLES30.glGetIntegerv(GLES30.GL_MAJOR_VERSION,major,0);GLES30.glGetIntegerv(GLES30.GL_MINOR_VERSION,minor,0)
            if(major[0]<3||major[0]==3&&minor[0]<1)return null
            shader=GLES31.glCreateShader(GLES31.GL_COMPUTE_SHADER);if(shader==0)return null
            GLES31.glShaderSource(shader,SHADER);GLES31.glCompileShader(shader)
            GLES31.glGetShaderiv(shader,GLES31.GL_COMPILE_STATUS,count,0);if(count[0]==0)return null
            program=GLES31.glCreateProgram();if(program==0)return null
            GLES31.glAttachShader(program,shader);GLES31.glLinkProgram(program)
            GLES31.glGetProgramiv(program,GLES31.GL_LINK_STATUS,count,0);if(count[0]==0)return null
            GLES31.glUseProgram(program)
            GLES31.glGenBuffers(1,buffer,0);if(buffer[0]==0)return null
            val bytes=size*size*4
            GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER,buffer[0])
            GLES31.glBufferData(GLES31.GL_SHADER_STORAGE_BUFFER,bytes,null,GLES31.GL_DYNAMIC_READ)
            GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER,0,buffer[0])
            fun loc(name:String)=GLES31.glGetUniformLocation(program,name)
            GLES31.glUniform1i(loc("n"),size);GLES31.glUniform1i(loc("cap"),iterations)
            GLES31.glUniform1i(loc("julia"),if(julia==null)0 else 1)
            GLES31.glUniform2f(loc("center"),cx.toFloat(),cy.toFloat())
            GLES31.glUniform2f(loc("constantValue"),(julia?.re?:0.0).toFloat(),(julia?.im?:0.0).toFloat())
            GLES31.glUniform1f(loc("span"),span.toFloat())
            GLES31.glDispatchCompute((size+7)/8,(size+7)/8,1)
            GLES31.glMemoryBarrier(GLES31.GL_SHADER_STORAGE_BARRIER_BIT or GLES31.GL_BUFFER_UPDATE_BARRIER_BIT)
            if(GLES31.glGetError()!=GLES31.GL_NO_ERROR)return null
            val mapped=GLES30.glMapBufferRange(GLES31.GL_SHADER_STORAGE_BUFFER,0,bytes,GLES30.GL_MAP_READ_BIT)?:return null
            val steps=IntArray(size*size)
            var unmapped=false
            try{
                if(mapped !is ByteBuffer)return null
                mapped.order(ByteOrder.nativeOrder()).asIntBuffer().get(steps)
            }finally{unmapped=GLES30.glUnmapBuffer(GLES31.GL_SHADER_STORAGE_BUFFER)}
            if(!unmapped||GLES31.glGetError()!=GLES31.GL_NO_ERROR||steps.any{it !in 0..iterations})return null
            val pixels=IntArray(steps.size){i->
                if(steps[i]==iterations)0xff000000.toInt()else{
                    val t=steps[i].toDouble()/iterations
                    0xff000000.toInt() or ((255*sqrt(t)).toInt() shl 16) or ((255*t).toInt() shl 8) or (255*(1-t)).toInt()
                }
            }
            return FractalMath.Raster(size,size,pixels)
        }catch(e:Exception){return null}catch(e:LinkageError){return null}finally{
            if(current){
                if(buffer[0]!=0)GLES31.glDeleteBuffers(1,buffer,0)
                if(program!=0)GLES31.glDeleteProgram(program)
                if(shader!=0)GLES31.glDeleteShader(shader)
                EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT)
            }
            if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface)
            if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context)
            // Keep the process-wide display initialized; terminating it could affect other renderers.
            EGL14.eglReleaseThread()
        }
    }
}
