package cn.practice.light;

import java.io.InterruptedIOException;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.HttpsURLConnection;


final class Jobs extends Thread {
    private static final ConcurrentHashMap<String,Jobs> jobs=new ConcurrentHashMap<>();
    private final Runnable task;
    private final String label;
    volatile boolean cancelled;
    volatile HttpsURLConnection connection;
    final StringBuilder parts=new StringBuilder();
    private Jobs(String name,Runnable work){super("kk-request");label=name;task=work;}
    static boolean start(String label,Runnable task){
        Jobs job=new Jobs(label,task);
        if(jobs.putIfAbsent(label,job)!=null)return false;
        job.start();return true;
    }
    public void run(){
        try{task.run();}
        finally{jobs.remove(label,this);}
    }
    static Jobs current(){return Thread.currentThread() instanceof Jobs?(Jobs)Thread.currentThread():null;}
    static boolean stopped(){Jobs job=current();return job!=null&&job.cancelled;}
    static void check() throws InterruptedIOException {
        if(stopped())throw new InterruptedIOException("已取消");
    }
    static boolean active(String label){return jobs.containsKey(label);}
    static void cancel(String label){
        cancelIfCurrent(label,jobs.get(label));
    }
    static void cancelIfCurrent(String label,Jobs job){
        if(job==null || jobs.get(label)!=job)return;
        job.cancelled=true;
        job.interrupt();
        HttpsURLConnection socket=job.connection;
        if(socket!=null)new Thread(()->{try{socket.disconnect();}catch(Exception ignored){}}).start();
    }
    static String timings(long total){
        Jobs job=current();
        String all="总耗时 "+total+" ms";
        return job==null?all:all+job.parts;
    }
}


