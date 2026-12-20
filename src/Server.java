package fm;

import com.google.gson.Gson;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static fm.Rules.*;

public final class Server {
    private static final Gson JSON=new Gson();
    private static final Map<String,Session> SESSIONS=new ConcurrentHashMap<>();
    private static final String ADMIN=System.getenv().getOrDefault("FM_ADMIN",Db.LOCAL?"demo2026":"");

    static final class Session {
        final String user;
        final Instant expiry=Instant.now().plusSeconds(3600);
        Session(String user) { this.user=user; }
        boolean expired() { return Instant.now().isAfter(expiry); }
    }

    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        check(ADMIN.length()>=8,"请配置 FM_ADMIN（至少八位）");
        try(Db db=new Db()) {
            if(Db.LOCAL) {
                db.initialize();
                if(!Files.exists(Paths.get("data/seeded"))) {
                    seed(new Hospital(db));
                    db.commit();
                    Files.createFile(Paths.get("data/seeded"));
                }
            }
            db.rows("SELECT pid FROM patient WHERE 1=0");
        }
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",Integer.getInteger("port",8787)),64);
        server.createContext("/",Server::serve);
        server.setExecutor(new ThreadPoolExecutor(8,8,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(64),new ThreadPoolExecutor.CallerRunsPolicy()));
        server.start();
        System.out.println("http://127.0.0.1:"+server.getAddress().getPort()+"  "+(Db.LOCAL?"H2":"RDS"));
    }

    private static void seed(Hospital h) throws Exception {
        String[] names={"雄凤山","乌仁吉","杨永信","全斗焕","吴军豹","阿古力"};
        String[] departments={"心血管内科","呼吸内科","儿科","骨科","皮肤科","心血管内科"};
        String[] skills={"高血压管理、心律失常与冠心病随访","慢性咳嗽、哮喘及呼吸系统疾病","儿童生长发育与常见呼吸道疾病","运动损伤、关节疼痛及脊柱疾病","过敏性皮炎、痤疮与皮肤屏障修复","心脏康复、血脂管理与心衰随访"};
        for(int i=0;i<names.length;i++) {
            String id="1000000"+i;
            h.doctor(id,names[i],departments[i],skills[i],UUID.randomUUID().toString(),false);
            for(int day=1;day<=7;day++)
                for(String time:new String[]{"08:30","09:00","10:30","14:00","15:30"})
                    h.add(id,LocalDate.now().plusDays(day)+" "+time);
        }
    }

    private static Object dispatch(HttpExchange ex,Db db,String action,Map<String,String> p) throws Exception {
        Hospital hospital=new Hospital(db);
        if("register".equals(action)) {
            hospital.profile(p,null);
            return "注册成功，请使用患者 ID 登录";
        }
        String token=ex.getRequestHeaders().getFirst("X-Session");
        if("login".equals(action)) {
            String user=p.get("pid"),pass=p.getOrDefault("password","");
            boolean ok=ADMIN.equals(pass) && "admin".equals(user);
            if(!"admin".equals(user)) {
                List<Map<String,String>> rows=db.rows("SELECT secret FROM patient WHERE pid=? AND active=1",digits(user,10));
                ok=!rows.isEmpty() && verify(pass,rows.get(0).get("secret"));
            }
            check(ok,"账号或密码不正确");
            SESSIONS.values().removeIf(Session::expired);
            String key=UUID.randomUUID().toString();
            SESSIONS.put(key,new Session(user));
            return key;
        }
        Session session=token==null?null:SESSIONS.get(token);
        check(session!=null && !session.expired(),"请重新登录");
        if(action.equals("logout")) { SESSIONS.remove(token); return "已退出"; }
        hospital.complete();
        if(session.user.equals("admin")) {
            if(action.equals("sample")) return FilesIO.sample();
            return hospital.admin(action,p);
        }
        return hospital.patient(action,session.user,p);
    }

    private static void serve(HttpExchange ex) throws IOException {
        String path=ex.getRequestURI().getPath();
        ex.getResponseHeaders().set("Cache-Control","no-store");
        try {
            if(Arrays.asList("/","/app.js","/style.css").contains(path)) {
                String file=path.equals("/")?"/index.html":path;
                send(ex,200,file.endsWith("js")?"application/javascript":file.endsWith("css")?"text/css":"text/html",Files.readAllBytes(Paths.get("web"+file)));
                return;
            }
            check(path.startsWith("/api/") && ex.getRequestMethod().equals("POST"),"无效请求");
            String action=path.substring(5);
            ByteArrayOutputStream body=new ByteArrayOutputStream();
            byte[] buf=new byte[8192];
            int n;
            while((n=ex.getRequestBody().read(buf))!=-1) {
                check(body.size()+n<=3000000,"文件过大");
                body.write(buf,0,n);
            }
            Map<String,String> p=JSON.fromJson(body.toString("UTF-8"),new com.google.gson.reflect.TypeToken<Map<String,String>>(){}.getType());
            Object result;
            try(Db db=new Db()) {
                result=dispatch(ex,db,action,p);
                db.commit();
            }
            if(result instanceof byte[]) send(ex,200,action.equals("pdf")?"application/pdf":"application/vnd.ms-excel",(byte[])result);
            else send(ex,200,"application/json",JSON.toJson(result).getBytes("UTF-8"));
        } catch(Exception e) {
            String msg="输入格式有误，请检查日期与字段";
            if(e instanceof IllegalArgumentException) msg=e.getMessage();
            else if(e instanceof SQLException) {
                String state=((SQLException)e).getSQLState();
                msg=state!=null && state.startsWith("23")?"记录重复或仍有关联数据，请检查编号和排班":"数据库操作失败，请稍后重试";
                System.err.println("SQLState "+state);
            } else System.err.println(e.getClass().getName());
            send(ex,400,"application/json",JSON.toJson(msg).getBytes("UTF-8"));
        } finally { ex.close(); }
    }

    private static void send(HttpExchange ex,int code,String type,byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type",type+"; charset=UTF-8");
        ex.sendResponseHeaders(code,bytes.length);
        ex.getResponseBody().write(bytes);
    }
}
