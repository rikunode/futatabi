"""Check the exact beta.3 APK leaf stubs preserve all original array entries.
No Dart allocation or stock action call is made by these leaf stubs.
Requires Unicorn, as used by the production predicate gate.
"""
import struct, sys, zipfile
from unicorn import Uc, UC_ARCH_ARM64, UC_MODE_ARM
from unicorn.arm64_const import *

def check(lib, site, continuation, slots, insertion, added, setting):
    u=Uc(UC_ARCH_ARM64, UC_MODE_ARM)
    start=site&~0xfff
    u.mem_map(start,0x1000)
    u.mem_write(start,lib[start:start+0x1000])
    u.mem_map(0xaa7000,0x1000)
    u.mem_write(0xaa7000,lib[0xaa7000:0xaa8000])
    pp=0x1000000
    u.mem_map(pp,0x30000)
    spacer=0x1111
    u.mem_write(pp+0x29898,struct.pack("<Q",spacer))
    u.mem_write(pp+0x6480,struct.pack("<Q",0x2222))
    arr=0x2000101
    stack=0x3000800
    u.mem_map(0x2000000,0x1000)
    u.mem_map(0x3000000,0x1000)
    original=[0x401+4*i for i in range(slots)]
    u.mem_write(arr+0xf,struct.pack("<"+"I"*slots,*original))
    u.mem_write(stack-0x40,struct.pack("<Q",arr))
    u.reg_write(UC_ARM64_REG_X27,pp)
    u.reg_write(UC_ARM64_REG_X29,stack)
    u.reg_write(UC_ARM64_REG_X2,arr)
    before=bytes(u.mem_read(0x2000000,0x1000))
    u.emu_start(site,continuation,count=100)
    assert u.reg_read(UC_ARM64_REG_PC)==continuation
    assert u.reg_read(UC_ARM64_REG_X1)==0x2222
    expected=original[:insertion]+[spacer]*added+original[insertion:]
    assert list(struct.unpack("<"+"I"*len(expected),u.mem_read(arr+0xf,4*len(expected))))==expected
    offset=arr+0xf-0x2000000
    after=bytes(u.mem_read(0x2000000,0x1000))
    assert before[:offset]==after[:offset] and before[offset+4*len(expected):]==after[offset+4*len(expected):]
    print("PASS", "settings" if setting else "menu", "preserved",slots,"stock entries, reserved",added)

if __name__=="__main__":
    with zipfile.ZipFile(sys.argv[1]) as z:
        lib=z.read("lib/arm64-v8a/libapp.so")
    for addr,expected in [(0x873e94,0xd2800202),(0x873eec,0xd2800200),
                          (0x8ea1c4,0xd2800342),(0x8ea7cc,0xd2800340)]:
        assert struct.unpack_from("<I",lib,addr)[0]==expected,hex(addr)
    check(lib,0x873ed4,0x873ed8,6,4,2,False)
    check(lib,0x8ea7b4,0x8ea7b8,12,6,1,True)
