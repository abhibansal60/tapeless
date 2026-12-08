# Slow continuous figure-eight over the floor for N seconds, so ARCore sees parallax.
import sys, math, time, grpc, emulator_controller_pb2 as pb, emulator_controller_pb2_grpc as rpc
stub = rpc.EmulatorControllerStub(grpc.insecure_channel("localhost:8558"))
t0 = time.time(); dur = float(sys.argv[1])
while (t := time.time() - t0) < dur:
    x, z = 0.3 * math.sin(t * 0.6), 0.15 * math.sin(t * 1.2)
    stub.setPhysicalModel(pb.PhysicalModelValue(target=pb.PhysicalModelValue.POSITION, value=pb.ParameterValue(data=[x, 0, z])))
    time.sleep(0.03)
