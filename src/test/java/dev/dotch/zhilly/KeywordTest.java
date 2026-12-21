package dev.dotch.zhilly;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.File;

public class KeywordTest {
    float[][] sample(int hz,int duration){
        short[] pcm=new short[duration];
        for(int i=0;i<duration;i++){
            double x=(double)i/duration;
            pcm[i]=(short)(10000*Math.sin(2*Math.PI*i*(hz+x*260)/16000));
        }
        return Keyword.extract(pcm,duration);
    }
    @Test public void templatePersistence() throws Exception {
        Keyword k=new Keyword();k.refs.add(sample(420,9600));k.refs.add(sample(425,9300));k.refs.add(sample(410,9800));
        File file=File.createTempFile("local",".voice");
        try{
            k.save(file);Keyword restored=Keyword.load(file);
            assertTrue(restored.matches(sample(430,9550),1f));
            assertFalse(restored.matches(sample(3400,9450),1f));
            assertFalse(restored.matches(sample(420,32000),1f));
        }finally{file.delete();}
    }
}
