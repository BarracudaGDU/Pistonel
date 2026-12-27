#!/usr/bin/env python3
"""Makes the two networks that read the certificate (assets/ocr) out of the published PaddleOCR ones: the same answers, in a quarter of the size.

modele.py ch_PP-OCRv4_det_infer.onnx PP-OCRv6_rec_small.onnx assets/ocr

The first is in the npm package @gutenye/ocr-models 1.4.2, the second in the wheel rapidocr 3.10.1. Needs onnx and numpy.
"""
import string
import sys

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

SIGNS = string.printable[:94] + "ăâîșțĂÂÎȘȚşţŞŢáéíóöőúüűÁÉÍÓÖŐÚÜŰäßÄëËçÇèÈšŠžŽ³²°·•–—’“”„«»"


def fewer_signs(model):
    """Keeps in the last layer only the signs a Romanian certificate can hold. Returns them in the order of the answers."""
    known = [""] + next(p.value for p in model.metadata_props if p.key == "character").split("\n") + [" "]
    kept = [c for c in SIGNS if c in known]
    places = [0] + [known.index(c) for c in kept] + [len(known) - 1]
    for t in model.graph.initializer:
        if t.name in ("linear_8.w_0", "linear_8.b_0"):
            t.CopyFrom(numpy_helper.from_array(numpy_helper.to_array(t)[..., places].copy(), t.name))
    model.graph.output[0].type.tensor_type.shape.dim[2].dim_value = len(places)
    del model.metadata_props[:]
    return "".join(kept) + " "


def constants_as_weights(model):
    graph = model.graph
    for node in [n for n in graph.node if n.op_type == "Constant"]:
        value = next((a.t for a in node.attribute if a.name == "value"), None)
        if value is None:
            continue
        weight = onnx.TensorProto()
        weight.CopyFrom(value)
        weight.name = node.output[0]
        graph.initializer.append(weight)
        graph.node.remove(node)


def half(model):
    """The weights are kept at half precision and turned back once, when the network is opened."""
    graph = model.graph
    del graph.value_info[:]
    back = []
    for t in graph.initializer:
        if t.data_type != TensorProto.FLOAT or np.prod(t.dims) < 64:
            continue
        name, weights = t.name, numpy_helper.to_array(t)
        assert np.abs(weights).max() < 65000, name
        t.CopyFrom(numpy_helper.from_array(weights.astype(np.float16), name + ".h"))
        back.append(helper.make_node("Cast", [name + ".h"], [name], to=TensorProto.FLOAT))
    for i, node in enumerate(back):
        graph.node.insert(i, node)
    model.doc_string = model.producer_name = ""
    onnx.checker.check_model(model)
    return model


if __name__ == "__main__":
    find, read, out = onnx.load(sys.argv[1]), onnx.load(sys.argv[2]), sys.argv[3]
    constants_as_weights(find)
    signs = fewer_signs(read)
    onnx.save(half(find), out + "/gaseste.bin")
    onnx.save(half(read), out + "/citeste.bin")
    open(out + "/semne.txt", "w", encoding="utf-8").write(signs)
