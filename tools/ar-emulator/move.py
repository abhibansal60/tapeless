# usage: move.py <POSITION|ROTATION> x y z [steps] [interval_s]  -- glides the virtual-scene camera to the target
import sys, time, glob, grpc, emulator_controller_pb2 as pb, emulator_controller_pb2_grpc as rpc
import os
ch = grpc.insecure_channel(f"localhost:{os.environ.get('EMU_GRPC', '8558')}")  # emulator started with -grpc <port>, no token
stub = rpc.EmulatorControllerStub(ch)
md = []
kind = getattr(pb.PhysicalModelValue, sys.argv[1])
target = [float(v) for v in sys.argv[2:5]]
steps = int(sys.argv[5]) if len(sys.argv) > 5 else 20
dt = float(sys.argv[6]) if len(sys.argv) > 6 else 0.1
cur = stub.getPhysicalModel(pb.PhysicalModelValue(target=kind), metadata=md).value.data
cur = list(cur) or [0, 0, 0]
for i in range(1, steps + 1):
    v = [c + (t - c) * i / steps for c, t in zip(cur, target)]
    stub.setPhysicalModel(pb.PhysicalModelValue(target=kind, value=pb.ParameterValue(data=v)), metadata=md)
    time.sleep(dt)
print(sys.argv[1], "now", stub.getPhysicalModel(pb.PhysicalModelValue(target=kind), metadata=md).value.data)
