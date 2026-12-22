package cn.edu.course.im.server;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;


public class UserRegistry {
    private final ConcurrentHashMap<String, ClientSession> users = new ConcurrentHashMap<>();
    public boolean register(String username, ClientSession session ){
        return users.putIfAbsent(username,session) == null;
    }

    public boolean remove(String username, ClientSession session) {
        return username != null && users.remove(username, session);
    }
    public ClientSession find(String username){
       return users.getOrDefault(username,null);
    }
    public List<String> onlineUsers(){
        return users.keySet().stream().sorted().toList();
    }
    public Collection<ClientSession> sessions() {
        return List.copyOf(users.values());
    }
    public int size() {
        return users.size();
    }
}
