package com.dawnduskterminal.client;

import net.neoforged.fml.loading.FMLPaths;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;

/** 参数错误会禁用内核，因此每个用例须在独立进程中运行。 */
public final class NativeMeshBoundaryTest {
    public static void main(String[] args) throws Exception {
        FMLPaths.loadAbsolutePaths(Files.createTempDirectory("native-mesh-boundary"));
        if (!NativeMesh.isAvailable()) {
            throw new AssertionError(NativeMesh.failureDescription());
        }
        float[] vertices = new float[2 * NativeMesh.VERTEX_FLOATS];
        if (args[0].equals("overlap")) {
            reject("网格创建失败", () -> NativeMesh.createMesh(vertices, new int[] {0, 1}, new int[] {2, 1}, new int[2]));
            return;
        }

        // 单线程消除重复编号用例的并发写入风险。只读用例不提交任何顶点。
        long pool = NativeMesh.createPool(1);
        long mesh = NativeMesh.createMesh(vertices, new int[] {1, 0, 0}, new int[] {1, 0, 1}, new int[3]);
        try {
            var matrices = ByteBuffer.allocateDirect(2 * 16 * Float.BYTES);
            var normals = ByteBuffer.allocateDirect(2 * 9 * Float.BYTES);
            var ids = ByteBuffer.allocateDirect(2 * Integer.BYTES).order(ByteOrder.nativeOrder());
            var output = ByteBuffer.allocateDirect(vertices.length * Float.BYTES);
            ids.putInt(Integer.BYTES, 2);
            for (int frame = 0; frame < 2; frame++) {
                if (NativeMesh.transform(pool, mesh, matrices, normals, ids, 2, output) != 2) {
                    throw new AssertionError("合法批次变换失败");
                }
            }
            switch (args[0]) {
                case "duplicate" -> {
                    ids.putInt(Integer.BYTES, 0);
                    reject("参数不合法", () -> NativeMesh.transform(pool, mesh, matrices, normals, ids, 2, output));
                }
                case "readonly" ->
                    reject(
                            "只读",
                            () -> NativeMesh.transform(
                                    pool, mesh, matrices, normals, ids, 0, output.asReadOnlyBuffer()));
                case "handles" ->
                    reject("句柄已失效", () -> NativeMesh.transform(mesh, pool, matrices, normals, ids, 0, output));
                default -> throw new IllegalArgumentException(args[0]);
            }
        } finally {
            NativeMesh.destroyMesh(mesh);
            NativeMesh.destroyPool(pool);
        }
    }

    private static void reject(String reason, Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("未拒绝无效输入：" + reason);
        } catch (NativeMesh.NativeMeshException expected) {
            if (!expected.getMessage().contains(reason) || NativeMesh.isAvailable()) {
                throw new AssertionError(expected);
            }
        }
    }
}
