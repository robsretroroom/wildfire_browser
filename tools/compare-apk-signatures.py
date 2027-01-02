# compare-apk-signatures.py <old apk> <new apk>: SAME KEY when both are signed with one key, so one installs over the other
import struct,hashlib,sys
u=lambda b,k:struct.unpack('<I',b[k:k+4])[0]
def cert(f):
    d=open(f,'rb').read(); e=d.rfind(b'PK\x05\x06'); cd=u(d,e+16)
    assert d[cd-16:cd]==b'APK Sig Block 42'; n=struct.unpack('<Q',d[cd-24:cd-16])[0]; p=cd-n; o=set()
    while p<cd-24:
        l,i=struct.unpack('<QI',d[p:p+12]); v=d[p+12:p+8+l]; p+=8+l
        if i in(0x7109871a,0xf05368c0):
            sd=v[12:12+u(v,8)]; k=4+u(sd,0); c=sd[k+4:]; o.add(hashlib.sha256(c[4:4+u(c,0)]).hexdigest())
    return o
a,b=map(cert,sys.argv[1:]); print(a,b,'SAME KEY' if a==b and a else 'DIFFERENT')
