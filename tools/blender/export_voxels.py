"""Export the active closed Blender mesh as a NEXORA voxel JSON blueprint.

Each material slot must have an integer custom property named nexora_block_id.
Optional scene property nexora_voxel_size controls the size of one Minecraft block.
Apply object transforms before exporting for predictable block alignment.
"""
import bpy
import bmesh
import json
import math
from pathlib import Path
from mathutils import Vector
from mathutils.bvhtree import BVHTree

MAX_DIMENSION = 16
MAX_BLOCKS = 250_000


def export_active_mesh():
    obj = bpy.context.view_layer.objects.active
    if obj is None or obj.type != "MESH":
        raise RuntimeError("Select one mesh object and make it active.")

    voxel = float(bpy.context.scene.get("nexora_voxel_size", 1.0))
    if not math.isfinite(voxel) or voxel <= 0:
        raise RuntimeError("nexora_voxel_size must be positive.")

    depsgraph = bpy.context.evaluated_depsgraph_get()
    evaluated = obj.evaluated_get(depsgraph)
    mesh = evaluated.to_mesh()
    bm = bmesh.new()
    try:
        bm.from_mesh(mesh)
        bm.transform(obj.matrix_world)
        bm.normal_update()
        if not bm.faces or any(not edge.is_manifold for edge in bm.edges):
            raise RuntimeError("Mesh must be closed and manifold.")
        bm.faces.ensure_lookup_table()
        bvh = BVHTree.FromBMesh(bm, epsilon=0.0001)

        vertices = [v.co for v in bm.verts]
        minimum = Vector(tuple(min(v[i] for v in vertices) for i in range(3)))
        maximum = Vector(tuple(max(v[i] for v in vertices) for i in range(3)))
        origin = Vector(tuple(math.floor(minimum[i] / voxel) * voxel for i in range(3)))
        size = [max(1, math.ceil((maximum[i] - origin[i]) / voxel)) for i in range(3)]
        if any(n > MAX_DIMENSION for n in size):
            raise RuntimeError(f"Dimensions {size} exceed limit {MAX_DIMENSION}.")

        palette = {"air": 0}
        slot_ids = []
        for slot in obj.material_slots:
            material = slot.material
            if material is None:
                slot_ids.append(1)
                palette["default_stone"] = 1
                continue
            block_id = material.get("nexora_block_id")
            if type(block_id) is not int or not 0 <= block_id <= 65535:
                raise RuntimeError(
                    "Material " + material.name + " needs integer custom property nexora_block_id."
                )
            palette[material.name] = block_id
            slot_ids.append(block_id)

        blocks = []
        epsilon = voxel * 0.001
        ray_length = size[0] * voxel + 2 * voxel
        for iz in range(size[2]):
            z = origin.z + (iz + 0.5) * voxel
            for iy in range(size[1]):
                y = origin.y + (iy + 0.5) * voxel
                ray_start = Vector((origin.x - voxel, y, z))
                inside = False
                previous_x = None
                previous_block = 1
                for _ in range(size[0] * 2 + 8):
                    hit, normal, face_index, distance = bvh.ray_cast(
                        ray_start, Vector((1.0, 0.0, 0.0)), ray_length
                    )
                    if hit is None:
                        break
                    face = bm.faces[face_index]
                    material_index = face.material_index
                    hit_block = slot_ids[material_index] if material_index < len(slot_ids) else 1
                    if inside and previous_x is not None:
                        first = max(0, math.ceil((previous_x - origin.x) / voxel - 0.5))
                        last = min(size[0] - 1, math.floor((hit.x - origin.x) / voxel - 0.5))
                        for ix in range(first, last + 1):
                            blocks.append([ix, iy, iz, previous_block])
                            if len(blocks) > MAX_BLOCKS:
                                raise RuntimeError("Voxel count exceeds 250000.")
                    inside = not inside
                    previous_x = hit.x
                    previous_block = hit_block
                    ray_start = hit + Vector((epsilon, 0.0, 0.0))
                if inside:
                    raise RuntimeError("Ray ended inside mesh; check normals and mesh closure.")

        if not blocks:
            raise RuntimeError("No voxels generated. Check model scale and voxel size.")
        used_ids = {block[3] for block in blocks}
        compact_palette = {name: block_id for name, block_id in palette.items() if block_id in used_ids}
        data = {
            "format": "nexora-voxel-structure",
            "version": 1,
            "name": obj.name.lower().replace(" ", "_"),
            "size": size,
            "origin": [0, 0, 0],
            "palette": compact_palette,
            "blocks": blocks,
        }
        folder = Path(bpy.path.abspath("//")) if bpy.data.filepath else Path.cwd()
        output = folder / (data["name"] + ".json")
        output.write_text(json.dumps(data, indent=2), encoding="utf-8")
        print("NEXORA exported", len(blocks), "voxels to", output)
    finally:
        bm.free()
        evaluated.to_mesh_clear()


if __name__ == "__main__":
    export_active_mesh()
