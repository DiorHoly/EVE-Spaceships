package com.eveships.client.render;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * A ship hull render mesh converted from the EVE Online STL exports
 * (assets/eveships/models/entity/ship_&lt;id&gt;.mesh.gz).
 *
 * Current format EVM2: int32 magic "EVM2", int32 triangle count, then per triangle
 * 9 float32 vertex positions, 9 float32 vertex normals (smooth, angle-welded) and
 * 6 float32 UVs (box-projected so the hull albedo livery can be sampled).
 * The legacy EVM1 layout (9 positions + 1 face normal, no UV) is still read as fallback.
 */
public final class ShipMesh {
    private static final int MAGIC1 = 0x314D5645; // "EVM1"
    private static final int MAGIC2 = 0x324D5645; // "EVM2"
    private static final Map<String, ShipMesh> CACHE = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();

    public final int triCount;
    public final float[] pos;   // 9 floats per triangle
    public final float[] nrm;   // 9 floats per triangle: 3 vertex normals
    public final float[] uv;    // 6 floats per triangle: uv per vertex
    public final float[] shade; // 3 floats per triangle: baked per-vertex light

    private ShipMesh(int triCount, float[] pos, float[] nrm, float[] uv, float[] shade) {
        this.triCount = triCount;
        this.pos = pos;
        this.nrm = nrm;
        this.uv = uv;
        this.shade = shade;
    }

    /** Returns the mesh for a hull, or null when no mesh was exported (box model fallback). */
    public static ShipMesh get(String hullId) {
        ShipMesh cached = CACHE.get(hullId);
        if (cached != null) {
            return cached;
        }
        if (MISSING.contains(hullId)) {
            return null;
        }
        ShipMesh mesh = load(hullId);
        if (mesh == null) {
            MISSING.add(hullId);
            return null;
        }
        CACHE.put(hullId, mesh);
        return mesh;
    }

    private static ShipMesh load(String hullId) {
        String path = "/assets/eveships/models/entity/ship_" + hullId + ".mesh.gz";
        try (InputStream raw = ShipMesh.class.getResourceAsStream(path)) {
            if (raw == null) {
                return null;
            }
            byte[] all;
            try (InputStream gz = new GZIPInputStream(raw)) {
                all = gz.readAllBytes();
            }
            ByteBuffer bb = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
            int magic = bb.getInt();
            if (magic != MAGIC1 && magic != MAGIC2) {
                return null;
            }
            int n = bb.getInt();
            if (n <= 0 || n > 200_000) {
                return null;
            }
            float[] pos = new float[n * 9];
            float[] nrm = new float[n * 9];
            float[] uv = new float[n * 6];
            if (magic == MAGIC2) {
                for (int i = 0; i < n; i++) {
                    for (int k = 0; k < 9; k++) {
                        pos[i * 9 + k] = bb.getFloat();
                    }
                    for (int k = 0; k < 9; k++) {
                        nrm[i * 9 + k] = bb.getFloat();
                    }
                    for (int k = 0; k < 6; k++) {
                        uv[i * 6 + k] = bb.getFloat();
                    }
                }
            } else {
                for (int i = 0; i < n; i++) {
                    for (int k = 0; k < 9; k++) {
                        pos[i * 9 + k] = bb.getFloat();
                    }
                    float nx = bb.getFloat();
                    float ny = bb.getFloat();
                    float nz = bb.getFloat();
                    for (int k = 0; k < 3; k++) {
                        nrm[i * 9 + k * 3] = nx;
                        nrm[i * 9 + k * 3 + 1] = ny;
                        nrm[i * 9 + k * 3 + 2] = nz;
                        uv[i * 6 + k * 2] = 0.5f;
                        uv[i * 6 + k * 2 + 1] = 0.5f;
                    }
                }
            }
            float[] shade = new float[n * 3];
            for (int i = 0; i < n * 3; i++) {
                float nx = nrm[i * 3];
                float ny = nrm[i * 3 + 1];
                float nz = nrm[i * 3 + 2];
                // soft top-down key light: makes the hull plating read in 3D
                float d = Math.max(0.0f, ny * 0.72f + nz * 0.30f + nx * 0.22f);
                shade[i] = 0.50f + 0.55f * d;
            }
            return new ShipMesh(n, pos, nrm, uv, shade);
        } catch (Exception e) {
            return null;
        }
    }
}
