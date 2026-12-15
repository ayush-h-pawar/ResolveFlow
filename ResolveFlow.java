import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class ResolveFlow {
    static final Path file=Path.of("desk.properties");
    static Properties db=new Properties();
    record Session(String email,long expiry){}
    static Map<String,Session> sessions=new HashMap<>();
    static long now(){return System.currentTimeMillis();}
    static String get(String key){return db.getProperty(key,"");}
    static void put(String key,Object value){db.setProperty(key,value.toString());}
    static void require(boolean ok,String message){if(!ok) throw new IllegalArgumentException(message);}
    static String hash(String password,String salt)throws Exception{
        var spec=new PBEKeySpec(password.toCharArray(),salt.getBytes(UTF_8),600000,256);
        return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());
    }
    static void save()throws Exception{
        Path tmp=Path.of("desk.tmp");
        try(var out=Files.newOutputStream(tmp)){db.store(out,null);}
        Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    static void event(String t,String actor,String action){
        put(t+"version",UUID.randomUUID());
        put(t+"history",now()+" "+actor+" · "+action.replaceAll("\\s+"," ")+"\n"+get(t+"history"));
    }
    static synchronized void escalate(){
        var prior=(Properties)db.clone();
        try{
            for(String k:db.stringPropertyNames()) if(k.endsWith("/due")){
                String t=k.substring(0,k.length()-3);
                if(Long.parseLong(get(k))<=now() && !get(t+"status").equals("Resolved") && get(t+"urgent").isEmpty()){
                    put(t+"urgent","yes");
                    event(t,"System","SLA breached · escalated to admin queue");
                }
            }
            if(!prior.equals(db))save();
        }catch(Exception e){db=prior;e.printStackTrace();}
    }
    static String field(Map<String,String> p,String k){
        String v=p.getOrDefault(k,"").strip();
        require(!v.isBlank()&&v.length()<=2000,"Missing or oversized "+k);
        return v;
    }
    static String enc(String s){return URLEncoder.encode(s,UTF_8);}
    static String view(String email){
        String w=get("org/"+email),role=get(w+"member/"+email);
        StringBuilder b=new StringBuilder("email="+enc(email)+"&role="+role);
        for(String key:db.stringPropertyNames())if(key.startsWith(w)){
            String k=key.substring(w.length());
            if(role.equals("Requester")){
                if(k.startsWith("ticket/")&&!get(w+k.split("/")[0]+"/"+k.split("/")[1]+"/author").equals(email))continue;
                if(k.startsWith("member/"))continue;
            }
            b.append("&"+enc(k)+"="+enc(get(key)));
        }
        return b.toString();
    }
    static String api(Headers x,Map<String,String> p)throws Exception{
        String op=field(p,"op");
        String sid=Arrays.stream(x.getFirst("Cookie")==null?new String[0]:x.getFirst("Cookie").split("; *"))
            .filter(s->s.startsWith("rh=")).map(s->s.substring(3)).findFirst().orElse("");
        sessions.values().removeIf(s->s.expiry()<now());
        if(op.equals("logout")){sessions.remove(sid);return "";}
        Session session=sessions.get(sid);
        String me=session==null?"":session.email();
        String w=get("org/"+me),role=get(w+"member/"+me);
        if(Set.of("login","register","member").contains(op)){
            String email=field(p,"email").toLowerCase(Locale.ROOT),pass=field(p,"password");
            require(email.matches("[a-z0-9._+-]{1,64}@[a-z0-9.-]{1,100}"),"Enter a valid email");
            if(op.equals("login")){
                require(!get("org/"+email).isEmpty()&&hash(pass,get("salt/"+email)).equals(get("hash/"+email)),"Incorrect email or password");
            }else{
                require(op.equals("register")||role.equals("Admin"),"Admin required");
                require(get("org/"+email).isEmpty()&&pass.length()>=10,"Email already registered or password shorter than 10 characters");
                String r="Admin";
                if(op.equals("register")){
                    w=UUID.randomUUID()+"/";
                    put(w+"name",field(p,"name"));
                }else{
                    r=field(p,"role");
                    require(Set.of("Agent","Requester").contains(r),"Invalid role");
                }
                put(w+"member/"+email,r);
                put("org/"+email,w);
                put("salt/"+email,UUID.randomUUID());
                put("hash/"+email,hash(pass,get("salt/"+email)));
                save();
                if(op.equals("member"))return view(me);
            }
            sid=UUID.randomUUID().toString();
            sessions.put(sid,new Session(email,now()+28800000));
            x.set("Set-Cookie","rh="+sid+"; HttpOnly; SameSite=Strict; Path=/");
            return view(email);
        }
        if(me.isEmpty()){require(op.equals("view"),"Sign in again");return "";}
        if(op.equals("view"))return view(me);
        String id=p.getOrDefault("id","");
        if(op.equals("create")){
            id=String.valueOf(Integer.parseInt(db.getProperty(w+"counter","1000"))+1);
            put(w+"counter",id);
        }
        require(id.matches("[0-9]+"),"Invalid ticket");
        String t=w+"ticket/"+id+"/";
        if(op.equals("create")){
            String priority=field(p,"priority");
            int hours=Map.of("Critical",1,"High",4,"Normal",24,"Low",72).getOrDefault(priority,0);
            require(hours>0,"Invalid priority");
            put(t+"priority",priority);
            put(t+"due",now()+3600000L*hours);
            put(t+"title",field(p,"title"));
            put(t+"body",field(p,"body"));
            put(t+"author",me);
            put(t+"status","Open");
            event(t,me,"Created ticket");
        }else{
            require(!get(t+"author").isEmpty()&&(!role.equals("Requester")||me.equals(get(t+"author"))),"Ticket unavailable");
            require(field(p,"version").equals(get(t+"version")),"Ticket changed. Refresh before saving.");
        }
        switch(op){
            case "create","comment" -> {
                if(op.equals("comment"))event(t,me,"Comment · "+field(p,"comment"));
                if(!p.getOrDefault("data","").isEmpty()){
                    String a=UUID.randomUUID().toString();
                    String data=fieldData(p.get("data"));
                    put(t+"file/"+a,data);
                    put(t+"label/"+a,field(p,"filename"));
                    event(t,me,"Attached "+field(p,"filename"));
                }
            }
            case "update" -> {
                String status=field(p,"status"),owner=p.getOrDefault("owner","");
                require(!role.equals("Requester")&&Set.of("Open","In progress","Resolved").contains(status),"Invalid update");
                require(owner.isEmpty()||Set.of("Agent","Admin").contains(get(w+"member/"+owner)),"Invalid owner");
                put(t+"status",status);put(t+"owner",owner);
                event(t,me,status+" · "+(owner.isEmpty()?"Unassigned":owner));
            }
            default -> throw new IllegalArgumentException("Invalid action");
        }
        save();
        return view(me);
    }
    static String fieldData(String data){
        require(Base64.getDecoder().decode(data).length<=512000,"Maximum attachment size is 500 KB");
        return data;
    }
    static synchronized String transact(Headers x,Map<String,String> p)throws Exception{
        Properties prior=(Properties)db.clone();
        try{return api(x,p);}catch(Exception e){db=prior;throw e;}
    }
    static void serve(HttpExchange x)throws IOException{
        int status=200;
        String type="text/plain",body;
        try{
            String path=x.getRequestURI().getPath();
            if(path.equals("/api")){
                require("POST".equals(x.getRequestMethod())&&"1".equals(x.getRequestHeaders().getFirst("X-Desk")),"Invalid request");
                byte[] bytes=x.getRequestBody().readNBytes(900001);
                require(bytes.length<=900000,"Attachment too large");
                Map<String,String> p=new HashMap<>();
                for(String item:new String(bytes,UTF_8).split("&")){
                    String[] pair=item.split("=",2);
                    if(pair.length==2)p.put(pair[0],URLDecoder.decode(pair[1],UTF_8));
                }
                Headers h=new Headers();h.putAll(x.getRequestHeaders());h.remove("Set-Cookie");
                body=transact(h,p);
                if(h.containsKey("Set-Cookie"))x.getResponseHeaders().set("Set-Cookie",h.getFirst("Set-Cookie"));
            }else{
                require(path.equals("/"),"Page unavailable");
                body=Files.readString(Path.of("index.html"));type="text/html";
            }
        }catch(IllegalArgumentException e){status=400;body=e.getMessage();}
        catch(Exception e){status=500;body="Storage error";e.printStackTrace();}
        x.getResponseHeaders().set("Content-Type",type+"; charset=utf-8");
        x.getResponseHeaders().set("Cache-Control","no-store");
        x.getResponseHeaders().set("X-Frame-Options","DENY");
        byte[] out=body.getBytes(UTF_8);
        x.sendResponseHeaders(status,out.length);
        try(var stream=x.getResponseBody()){stream.write(out);}
    }
    public static void main(String[] args)throws Exception{
        if(Files.exists(file))try(var in=Files.newInputStream(file)){db.load(in);}
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",8787),0);
        server.createContext("/",ResolveFlow::serve);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate(ResolveFlow::escalate,0,15,TimeUnit.SECONDS);
        server.start();
        System.out.println("http://127.0.0.1:8787");
    }
}
