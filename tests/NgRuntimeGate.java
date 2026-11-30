package dev.rikunode.futatabi.morpheprobe;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import java.io.File;
import java.nio.charset.StandardCharsets;

/** Isolated clone only. Does not send posts or modify persistent NG rules. */
public final class NgRuntimeGate extends Instrumentation {
    private static native int publish(byte[] rows);
    private static native long counters();
    private Bundle arguments;
    @Override public void onCreate(Bundle b){super.onCreate(b);arguments=b;start();}
    @Override public void onStart(){
        Bundle result=new Bundle();
        boolean loaded=false;
        try {
            if(!"com.nanasaki.ftutter.videogate".equals(getTargetContext().getPackageName()))
                throw new IllegalStateException("isolated clone required");
            System.load(new File(getContext().getApplicationInfo().nativeLibraryDir,"libngruntimeprobe.so").getAbsolutePath());
            loaded=true;
            Intent launch=getTargetContext().getPackageManager().getLaunchIntentForPackage(getTargetContext().getPackageName());
            if(launch==null)throw new IllegalStateException("no clone launcher");
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivitySync(launch);
            long initial=-1;
            for(int i=0;i<30;i++){initial=counters();if(initial!=-1)break;SystemClock.sleep(500);}
            if(initial==-1)throw new IllegalStateException("guarded loaded libapp not found");
            int first=publish(new byte[0]);
            if(first<=0||(first&1)!=0)throw new IllegalStateException("initial publication failed: "+first);
            if(publish(new byte[1])!=-2||publish(new byte[24])!=-4)
                throw new IllegalStateException("invalid row was not rejected");
            String number=arguments.getString("number","0000000000");
            int board=Integer.parseInt(arguments.getString("board","1"));
            if(board<1||board>6||!number.matches("[0-9]{10,20}"))throw new IllegalArgumentException("invalid fixture");
            byte[] row=new byte[24];
            row[0]=(byte)board;row[2]=(byte)number.length();
            System.arraycopy(number.getBytes(StandardCharsets.US_ASCII),0,row,3,number.length());
            int second=publish(row);
            if(second!=first+2)throw new IllegalStateException("row publication failed: "+second);
            Bundle stage=new Bundle();
            stage.putInt("published_sequence",second);
            sendStatus(1,stage);
            int wait=Integer.parseInt(arguments.getString("wait_ms","5000"));
            SystemClock.sleep(Math.max(0,Math.min(wait,60000)));
            long after=counters();
            int clear=publish(new byte[0]);
            if(clear!=second+2||after==-1)throw new IllegalStateException("clear failed");
            result.putLong("predicate_visits_delta",(after>>>32)-(initial>>>32));
            result.putLong("predicate_matches_delta",(after&0xffffffffL)-(initial&0xffffffffL));
            result.putInt("publish_sequence",second);result.putInt("clear_sequence",clear);
            result.putString("gate","JNI_PUBLISH_AND_CLEAR_PASS");
            finish(0,result);
        }catch(Throwable e){
            if(loaded)try{publish(new byte[0]);}catch(Throwable ignored){}
            result.putString("error",e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage()));
            finish(2,result);
        }
    }
}
