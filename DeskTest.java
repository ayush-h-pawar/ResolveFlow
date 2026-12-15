import com.sun.net.httpserver.Headers;
import java.util.*;
import java.nio.file.*;

public class DeskTest extends ResolveFlow {
    static Headers h=new Headers();
    static String call(String op,String... fields)throws Exception{
        Map<String,String> p=new HashMap<>();
        p.put("op",op);
        for(int i=0;i<fields.length;i+=2)p.put(fields[i],fields[i+1]);
        String result=transact(h,p);
        if(h.containsKey("Set-Cookie")){
            h.set("Cookie",h.getFirst("Set-Cookie").split(";")[0]);
            h.remove("Set-Cookie");
        }
        return result;
    }
    static void denied(String op,String... fields)throws Exception{
        try{call(op,fields);throw new AssertionError("Accepted "+op);}
        catch(IllegalArgumentException expected){}
    }
    public static void main(String[] args)throws Exception{
        if(Files.exists(file))throw new Exception("Run in an empty temporary folder");
        String pw=UUID.randomUUID().toString(),admin="admin@atlas.test",agent="maya@atlas.test",user="sam@atlas.test";
        call("register","name","Atlas Studio","email",admin,"password",pw);
        call("member","email",agent,"password",pw,"role","Agent");
        call("member","email",user,"password",pw,"role","Requester");
        String w=get("org/"+admin),t=w+"ticket/1001/";
        int i=0;
        for(String title:List.of("Restore access to analytics","VPN connection drops","Invoice export unavailable","Conference room audio","New developer onboarding","Update shared mailbox")){
            call("create","title",title,"body","The weekly report is due today. Please restore dashboard access for the operations team.","priority",List.of("High","Critical","Normal","Low","High","Normal").get(i++));
            if(i%2==0)call("update","id",""+(1000+i),"version",get(w+"ticket/"+(1000+i)+"/version"),"status",i==2?"Resolved":"In progress","owner",agent);
        }
        put(w+"ticket/1003/due",now()-5000);escalate();
        if(get(w+"ticket/1003/urgent").isEmpty())throw new AssertionError();
        Files.writeString(Path.of("open.txt"),call("view"));
        String v=get(t+"version");
        call("login","email",agent,"password",pw);
        call("update","id","1001","version",v,"status","In progress","owner",agent);
        denied("update","id","1001","version",v,"status","Resolved");
        call("comment","id","1001","version",get(t+"version"),"comment","Access restored. Please check the report.","filename","report.txt","data","T0s=");
        call("update","id","1001","version",get(t+"version"),"status","Resolved","owner",agent);
        call("login","email",admin,"password",pw);
        Files.writeString(Path.of("closed.txt"),call("view"));
        if(call("login","email",user,"password",pw).contains("analytics"))throw new AssertionError();
        denied("comment","id","1001","version",get(t+"version"),"comment","hidden");
        if(call("register","email","owner@second.test","name","Other","password",pw).contains("analytics"))throw new AssertionError();
        denied("update","id","1001","version",get(t+"version"),"status","Resolved");
        call("logout");
        if(!call("view").isEmpty())throw new AssertionError();
        System.out.println("PASS");
    }
}
