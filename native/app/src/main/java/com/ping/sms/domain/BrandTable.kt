package com.ping.sms.domain

/**
 * A business sender's brand (master prompt A6). [key] is stable and lower-case a-z0-9 (it is the file name of the bundled logo and
 * the `brandKey` Paddhu receives); [domain] is the ONLY thing ever sent to a logo service.
 */
data class Brand(val key: String, val name: String, val domain: String)

/**
 * Sender header -> brand. "AX-AXISBK-S", "VM-AXISBK-S" and "JD-AXISBK-T" all have the core AXISBK ([Phone.businessKey]); the core is
 * looked up here. Personal numbers have no core and are never looked up.
 *
 * UNVERIFIED: written from general knowledge of Indian DLT headers (no registry was consulted, no list was checked against a
 * source). A wrong or missing core only means "no logo" (initials), never a wrong person. Add new cores in [LINES].
 * Format of a line: `key | display name | brand website | CORE CORE CORE`.
 */
object BrandTable {
    private val LINES = """
axisbank | Axis Bank | axisbank.com | AXISBK AXISBN AXISCC AXISMB AXISMF AXISDB
hdfcbank | HDFC Bank | hdfcbank.com | HDFCBK HDFCBN HDFCCC HDFCCR HDFCBS HDFCSL HDFCFD
icicibank | ICICI Bank | icicibank.com | ICICIB ICICIT ICICIO ICICIN ICICCC ICICIC ICICBK
sbi | State Bank of India | sbi.co.in | SBIINB SBIPSG SBIUPI SBIBNK SBYONO SBIOTP SBIYNO SBICMP SBISMS ATMSBI
sbicard | SBI Card | sbicard.com | SBICRD SBICCS SBICARD
kotak | Kotak Mahindra Bank | kotak.com | KOTAKB KOTAKP KMBANK KOTAKM KOTAKC
yesbank | Yes Bank | yesbank.in | YESBNK YESBKB YESBNC YESBAN
idfcfirst | IDFC FIRST Bank | idfcfirstbank.com | IDFCFB IDFCBK IDFCFR
pnb | Punjab National Bank | pnbindia.in | PNBSMS PNBBNK PNBONE PUNBNK
bankofbaroda | Bank of Baroda | bankofbaroda.in | BOBSMS BOBTXN BOBCRD BOBANK BOBTRN
canara | Canara Bank | canarabank.com | CANBNK CANARA CANBKS
indusind | IndusInd Bank | indusind.com | INDUSB INDBNK INDUSI
unionbank | Union Bank of India | unionbankofindia.co.in | UNIONB UBOIBK UNIBNK UBINBK
boi | Bank of India | bankofindia.co.in | BOIIND BOIBNK BKOFIN
federalbank | Federal Bank | federalbank.co.in | FEDBNK FEDSMS FEDERL
idbibank | IDBI Bank | idbibank.in | IDBIBK IDBIBN IDBISM
aubank | AU Small Finance Bank | aubank.in | AUBANK AUSFBL
rblbank | RBL Bank | rblbank.com | RBLBNK RBLCRD RBLBKL
bandhanbank | Bandhan Bank | bandhanbank.com | BANDHN BNDHNB BANDHB
centralbank | Central Bank of India | centralbankofindia.co.in | CENTBK CBOIND
bankofmaharashtra | Bank of Maharashtra | bankofmaharashtra.in | MAHABK BOMBNK MAHBNK
iob | Indian Overseas Bank | iob.in | IOBCHN IOBBNK IOBSMS
indianbank | Indian Bank | indianbank.in | INDBNK INDIAN IBLBNK
ucobank | UCO Bank | ucobank.com | UCOBNK UCOSMS
scb | Standard Chartered | sc.com | SCBANK SCBIND STDCHR
hsbc | HSBC | hsbc.co.in | HSBCIN HSBCBK
amex | American Express | americanexpress.com | AMEXIN AMEXBK
dbs | DBS Bank | dbs.com | DBSBNK DBSIND
phonepe | PhonePe | phonepe.com | PHONPE PHNEPE PHONEP
paytm | Paytm | paytm.com | PAYTMB PYTMBK PAYTM PAYTMP PYTMPB
googlepay | Google Pay | pay.google.com | GOOGPY GPAYIN
amazonpay | Amazon Pay | amazon.in | AMZNPY AMAZON AMZNIN AMZNPA
mobikwik | MobiKwik | mobikwik.com | MOBIKW MBKWIK
freecharge | Freecharge | freecharge.in | FRCHRG FREECH
cred | CRED | cred.club | CREDCL CREDIN
jio | Jio | jio.com | JIOPAY JIOINF JIOCHT JIOSVC JIOCNM JIOFBR
airtel | Airtel | airtel.in | AIRTEL AIRTLP AIRBNK AIRXTR AIRTLL
vi | Vi (Vodafone Idea) | myvi.in | VILIND VIINFO VODAFN VODAFO VIMYVI
bsnl | BSNL | bsnl.co.in | BSNLTL BSNLMB BSNLIN BSNLCS
mtnl | MTNL | mtnl.in | MTNLDL MTNLMB
zerodha | Zerodha | zerodha.com | ZERODH ZRDHAK ZERODA
groww | Groww | groww.in | GROWWZ GROWWI GROWWS
upstox | Upstox | upstox.com | UPSTOX UPSTXS
angelone | Angel One | angelone.in | ANGELB ANGLBR ANGELO
swiggy | Swiggy | swiggy.com | SWIGGY SWIGGI SWGGYS
zomato | Zomato | zomato.com | ZOMATO ZOMATI ZOMAAT
blinkit | Blinkit | blinkit.com | BLINKT BLNKIT GROFRS
zepto | Zepto | zeptonow.com | ZEPTON ZEPTOO
bigbasket | bigbasket | bigbasket.com | BIGBSK BBSKET BIGBKT
dominos | Domino's | dominos.co.in | DOMINO DMNOSP
flipkart | Flipkart | flipkart.com | FLPKRT FLIPKT FKRTCH
myntra | Myntra | myntra.com | MYNTRA MYNTRS
ajio | AJIO | ajio.com | AJIOIN AJIOCO
nykaa | Nykaa | nykaa.com | NYKAAG NYKAAA NYKAAS
meesho | Meesho | meesho.com | MEESHO MESHOO
bookmyshow | BookMyShow | bookmyshow.com | BMYSHW BOOKMS
irctc | IRCTC | irctc.co.in | IRCTCI IRCTCS IRCTC
uber | Uber | uber.com | UBERIN UBERTP
ola | Ola | olacabs.com | OLACAB OLAMNY
razorpay | Razorpay | razorpay.com | RZRPAY RAZRPY
sanchar | Sanchar Saathi (DoT) | sancharsaathi.gov.in | DOTGOV ISATHI
ndma | NDMA | ndma.gov.in | NDMAEW NDMAAL
uidai | UIDAI (Aadhaar) | uidai.gov.in | UIDAII AADHAR UIDAIN
epfo | EPFO | epfindia.gov.in | EPFOHO EPFOIN
incometax | Income Tax Department | incometax.gov.in | ITDEPT INCTAX
nsdl | NSDL | nsdl.com | NSDLEG NSDLSM NSDLDP
cdsl | CDSL | cdslindia.com | CDSLEG CDSLIN
camsonline | CAMS | camsonline.com | CAMSMF CAMSON
kfintech | KFintech | kfintech.com | KFINTE KFINTC
amfi | AMFI | amfiindia.com | AMFIIN AMFIND
edelweissmf | Edelweiss Mutual Fund | edelweissmf.com | EDLAMC EDLWSS
ppfas | PPFAS Mutual Fund | amc.ppfas.com | PPFAMF PPFASM
hdfcmf | HDFC Mutual Fund | hdfcfund.com | HDFCMF HDFCAM
sbimf | SBI Mutual Fund | sbimf.com | SBIMFD SBIMFS SBIFMF
icicipruamc | ICICI Prudential Mutual Fund | icicipruamc.com | ICICIM ICIPRU IPRUMF
nipponmf | Nippon India Mutual Fund | mf.nipponindiaim.com | NIPPON NIPMFD RELMF
axismf | Axis Mutual Fund | axismf.com | AXISAM AXMFND
kotakmf | Kotak Mutual Fund | kotakmf.com | KOTAKA KOTMFS
licindia | LIC of India | licindia.in | LICIND LICOFI LICSMS
hdfclife | HDFC Life | hdfclife.com | HDFCLF HDFCLI HDFCLN
iciciprulife | ICICI Prudential Life | iciciprulife.com | IPRULF ICICIL
sbilife | SBI Life | sbilife.co.in | SBILIF SBILFE
starhealth | Star Health | starhealth.in | STARHL STARHI
bajajfinserv | Bajaj Finserv | bajajfinserv.in | BAJAJF BFLSMS BAJFIN BAJAJB
tatacapital | Tata Capital | tatacapital.com | TATACP TATACL
tataneu | Tata Neu | tataneu.com | TATANE TATNEU
""".trimIndent()

    val all: List<Brand>
    private val byCore: Map<String, Brand>
    private val byKey: Map<String, Brand>

    init {
        val brands = ArrayList<Brand>()
        val cores = HashMap<String, Brand>()
        for (line in LINES.lineSequence()) {
            if (line.isBlank()) continue
            val p = line.split("|").map { it.trim() }
            require(p.size == 4) { "bad brand line: $line" }
            val brand = Brand(p[0], p[1], p[2])
            require(Regex("^[a-z0-9]+$").matches(brand.key)) { "bad brand key: ${brand.key}" }
            brands.add(brand)
            for (core in p[3].split(" ").filter { it.isNotEmpty() }) {
                require(cores.put(core, brand) == null) { "core $core is listed twice" }
            }
        }
        all = brands
        byCore = cores
        byKey = brands.associateBy { it.key }
    }

    /** The brand of a business sender ("AX-AXISBK-S"), or null: phone numbers, short codes and unknown headers. */
    fun forSender(address: String?): Brand? = Phone.businessKey(address)?.let { byCore[it] }

    fun byKey(key: String?): Brand? = if (key == null) null else byKey[key]

    /** Every core in the table (tests and the handoff note). */
    fun coreCount(): Int = byCore.size
}
