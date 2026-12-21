public class MiniRedisTest {
 static void check(MiniRedisServer s,String c,String e){if(!e.equals(s.execute(c)))throw new AssertionError(c);}
 public static void main(String[] args){var s=new MiniRedisServer();check(s,"PING","PONG");check(s,"SET a hello world","OK");check(s,"GET a","hello world");check(s,"INCR n","1");check(s,"INCR n","2");check(s,"DEL a","1");check(s,"GET a","(nil)");check(s,"GET","ERR usage: GET key");System.out.println("OK");}
}
