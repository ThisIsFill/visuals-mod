package filevisuals;

public class Waypoint {
    public String name, dim, server;
    public int x, y, z;

    public Waypoint() {
    }

    public Waypoint(String name, int x, int y, int z, String dim, String server) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dim = dim;
        this.server = server;
    }
}
