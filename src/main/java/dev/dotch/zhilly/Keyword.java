package dev.dotch.zhilly;

import java.io.*;
import java.util.*;

/** Local, speaker-trained keyword templates. Input is 16 kHz mono, no raw recordings are stored. */
final class Keyword {
    static final int N=512, DIM=13;
    static final double[] win=new double[400], cos=new double[N], sin=new double[N];
    static final int[] band=new int[26];
    static {
        for(int i=0;i<400;i++) win[i]=.54-.46*Math.cos(2*Math.PI*i/399);
        for(int i=0;i<N;i++){cos[i]=Math.cos(2*Math.PI*i/N);sin[i]=Math.sin(2*Math.PI*i/N);}
        for(int i=0;i<26;i++) band[i]=(int)Math.round((N/16000.)*700*(Math.pow(1+7500./700,i/25.)-1));
    }
    static void fft(double[] x,double[] y){
        for(int i=1,j=0;i<N;i++){
            int k=N>>1;
            while((j&k)!=0){j^=k;k>>=1;}
            j^=k;
            if(i<j){double v=x[i];x[i]=x[j];x[j]=v;}
        }
        for(int n=2;n<=N;n*=2) for(int a=0;a<N;a+=n) for(int j=0;j<n/2;j++){
            int u=a+j,v=u+n/2,k=j*N/n;
            double re=x[v]*cos[k]+y[v]*sin[k],im=y[v]*cos[k]-x[v]*sin[k];
            x[v]=x[u]-re;y[v]=y[u]-im;x[u]+=re;y[u]+=im;
        }
    }
    static float[][] extract(short[] pcm,int length){
        int frames=(length-400)/160+1;
        float[][] out=new float[frames][DIM];
        double[] x=new double[N],y=new double[N],energy=new double[24];
        for(int t=0;t<frames;t++){
            Arrays.fill(x,0);Arrays.fill(y,0);
            for(int i=0;i<400;i++){
                int k=t*160+i;
                x[i]=(pcm[k]-.97*pcm[Math.max(0,k-1)])*win[i];
            }
            fft(x,y);
            for(int i=0;i<24;i++){
                double sum=1;
                int a=band[i],b=band[i+1],c=band[i+2];
                for(int k=a;k<c;k++) sum+=(x[k]*x[k]+y[k]*y[k])*(k<b?(k-a)/(double)(b-a):(c-k)/(double)(c-b));
                energy[i]=Math.log(sum);
            }
            double norm=.00001;
            for(int j=0;j<DIM;j++){
                double v=0;
                for(int i=0;i<24;i++) v+=energy[i]*Math.cos(Math.PI*(i+.5)*(j+1)/24);
                out[t][j]=(float)v;norm+=v*v;
            }
            for(int j=0;j<DIM;j++) out[t][j]/=Math.sqrt(norm);
        }
        return out;
    }
    static double distance(float[][] a,float[][] b) {
        if(a.length>b.length*1.85 || b.length>a.length*1.85) return 2;
        double[] prev=new double[b.length+1],row=new double[b.length+1];
        Arrays.fill(prev,1e6);prev[0]=0;
        for(int i=1;i<=a.length;i++){
            row[0]=1e6;
            for(int j=1;j<=b.length;j++){
                double cost=1;
                for(int k=0;k<DIM;k++) cost-=a[i-1][k]*b[j-1][k];
                row[j]=Math.min(prev[j-1],Math.min(prev[j],row[j-1])+.038)+Math.max(0,cost);
            }
            double[] z=prev;prev=row;row=z;
        }
        return prev[b.length]/Math.max(a.length,b.length);
    }
    final ArrayList<float[][]> refs=new ArrayList<>();
    boolean matches(float[][] sample,float sensitivity){
        if(refs.size()!=3) return false;
        double[] d=new double[3]; double typical=0;
        for(int i=0;i<3;i++){
            d[i]=distance(sample,refs.get(i));
            typical+=distance(refs.get(i),refs.get((i+1)%3))/3;
        }
        Arrays.sort(d);
        return (d[0]+d[1])*.5<Math.min(.36,Math.max(.14,typical*1.25+.022))*sensitivity;
    }
    void save(File file) throws IOException {
        File tmp=new File(file.getParentFile(),"word.new");
        try(DataOutputStream o=new DataOutputStream(new FileOutputStream(tmp))){
            for(float[][] ref:refs){o.writeInt(ref.length);for(float[] r:ref)for(float v:r)o.writeFloat(v);}
        }
        if(!tmp.renameTo(file)) throw new IOException();
    }
    static Keyword load(File file) throws IOException {
        Keyword k=new Keyword();
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))){
            for(int i=0;i<3;i++){
                int n=in.readInt();if(n<4 || n>250)throw new IOException();
                float[][] ref=new float[n][DIM];
                for(float[] r:ref) for(int j=0;j<DIM;j++)r[j]=in.readFloat();
                k.refs.add(ref);
            }
        }
        return k;
    }
}
